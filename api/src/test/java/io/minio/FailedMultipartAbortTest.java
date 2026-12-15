/*
 * MinIO Java SDK for Amazon S3 Compatible Cloud Storage, (C) 2026 MinIO, Inc.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package io.minio;

import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;
import okhttp3.mockwebserver.Dispatcher;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import org.junit.Assert;
import org.junit.Test;

public class FailedMultipartAbortTest {
  private static final long PART_SIZE = 5L * 1024 * 1024;
  private static final long OBJECT_SIZE = PART_SIZE + 1024;

  /** Five is OkHttp's default Dispatcher#maxRequestsPerHost. */
  @Test
  public void testFiveFailedMultipartUploadsToOneHostAreAborted() throws Exception {
    assertFailedUploadsAreAborted(5);
  }

  /** Control: with one connection slot to spare, every abort runs. */
  @Test
  public void testFourFailedMultipartUploadsToOneHostAreAborted() throws Exception {
    assertFailedUploadsAreAborted(4);
  }

  /** The upload future must not complete until the abort response arrives. */
  @Test
  public void testUploadFutureWaitsForAbortResponse() throws Exception {
    CountDownLatch abortStarted = new CountDownLatch(1);
    CountDownLatch releaseAbort = new CountDownLatch(1);
    MockWebServer server = new MockWebServer();
    server.setDispatcher(
        new Dispatcher() {
          @Override
          public MockResponse dispatch(RecordedRequest request) throws InterruptedException {
            String path = request.getPath();
            String method = request.getMethod();
            if ("POST".equals(method) && path.contains("uploads")) {
              return initiateResponse("object-0");
            }
            if ("PUT".equals(method) && path.contains("partNumber=")) {
              return partFailureResponse();
            }
            if ("DELETE".equals(method) && path.contains("uploadId=")) {
              abortStarted.countDown();
              releaseAbort.await(10, TimeUnit.SECONDS);
              return new MockResponse().setResponseCode(204);
            }
            return new MockResponse().setResponseCode(404);
          }
        });
    server.start();
    try (MinioAsyncClient client = newClient(server)) {
      CompletableFuture<ObjectWriteResponse> future = putObject(client, 0);
      Assert.assertTrue("abort was not attempted", abortStarted.await(10, TimeUnit.SECONDS));
      // Give a future that fails as soon as it schedules the abort a chance to complete.
      Thread.sleep(500);
      Assert.assertFalse("future completed before the abort response", future.isDone());
      releaseAbort.countDown();
      try {
        future.get(10, TimeUnit.SECONDS);
        Assert.fail("expected the original part failure");
      } catch (ExecutionException e) {
        Assert.assertTrue(
            "expected the original part error, got: " + e.getCause(),
            String.valueOf(e.getCause()).contains("part rejected"));
      }
    } finally {
      releaseAbort.countDown();
      server.shutdown();
    }
  }

  private static void assertFailedUploadsAreAborted(int uploads) throws Exception {
    CountDownLatch partUploads = new CountDownLatch(uploads);
    AtomicBoolean barrierTimedOut = new AtomicBoolean();
    Set<String> aborts = ConcurrentHashMap.newKeySet();
    MockWebServer server = new MockWebServer();
    server.setDispatcher(
        new Dispatcher() {
          @Override
          public MockResponse dispatch(RecordedRequest request) throws InterruptedException {
            String path = request.getPath();
            String method = request.getMethod();
            if ("POST".equals(method) && path.contains("uploads")) {
              return initiateResponse(objectKey(path));
            }
            if ("PUT".equals(method) && path.contains("partNumber=")) {
              // Let every part upload fail at the same moment.
              partUploads.countDown();
              if (!partUploads.await(10, TimeUnit.SECONDS)) {
                barrierTimedOut.set(true);
              }
              return partFailureResponse();
            }
            if ("DELETE".equals(method) && path.contains("uploadId=")) {
              aborts.add(objectKey(path) + "=" + queryValue(path, "uploadId"));
              return new MockResponse().setResponseCode(204);
            }
            return new MockResponse().setResponseCode(404);
          }
        });
    server.start();
    try (MinioAsyncClient client = newClient(server)) {
      List<CompletableFuture<ObjectWriteResponse>> futures = new ArrayList<>();
      for (int i = 0; i < uploads; i++) {
        futures.add(putObject(client, i));
      }
      try {
        CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]))
            .handle((result, error) -> null)
            .get(20, TimeUnit.SECONDS);
      } catch (TimeoutException e) {
        Assert.fail(
            uploads
                + " failed multipart uploads did not complete within 20 s; aborts received: "
                + aborts);
      }
      Assert.assertFalse(
          "part uploads did not fail together; barrier timed out", barrierTimedOut.get());
      for (CompletableFuture<ObjectWriteResponse> future : futures) {
        Assert.assertTrue(future.isCompletedExceptionally());
      }
      Assert.assertEquals(uploads, aborts.size());
      for (int i = 0; i < uploads; i++) {
        Assert.assertTrue(
            "missing abort for object-" + i + "; aborts: " + aborts,
            aborts.contains("object-" + i + "=upload-object-" + i));
      }
    } finally {
      server.shutdown();
    }
  }

  private static MinioAsyncClient newClient(MockWebServer server) {
    return MinioAsyncClient.builder()
        .endpoint(server.url(""))
        .credentials("access-key", "secret-key")
        .region("us-east-1")
        .build();
  }

  private static CompletableFuture<ObjectWriteResponse> putObject(
      MinioAsyncClient client, int index) throws Exception {
    return client.putObject(
        PutObjectArgs.builder().bucket("bucket").object("object-" + index).stream(
                new ByteArrayInputStream(new byte[(int) OBJECT_SIZE]), OBJECT_SIZE, PART_SIZE)
            .build());
  }

  private static MockResponse initiateResponse(String key) {
    return new MockResponse()
        .setResponseCode(200)
        .setHeader("Content-Type", "application/xml")
        .setBody(
            "<InitiateMultipartUploadResult><Bucket>bucket</Bucket><Key>"
                + key
                + "</Key><UploadId>upload-"
                + key
                + "</UploadId></InitiateMultipartUploadResult>");
  }

  private static MockResponse partFailureResponse() {
    return new MockResponse()
        .setResponseCode(400)
        .setHeader("Content-Type", "application/xml")
        .setBody(
            "<Error><Code>InvalidRequest</Code><Message>part rejected</Message>"
                + "<Resource>/bucket/object</Resource><RequestId>1</RequestId></Error>");
  }

  /** Path-style request path: /bucket/object-N?... */
  private static String objectKey(String path) {
    String withoutQuery = path.split("\\?", 2)[0];
    return withoutQuery.substring(withoutQuery.lastIndexOf('/') + 1);
  }

  private static String queryValue(String path, String name) {
    for (String pair : path.substring(path.indexOf('?') + 1).split("&")) {
      String[] kv = pair.split("=", 2);
      if (kv[0].equals(name) && kv.length == 2) {
        return kv[1];
      }
    }
    return "";
  }
}
