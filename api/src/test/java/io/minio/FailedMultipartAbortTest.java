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
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;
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

  private static void assertFailedUploadsAreAborted(int uploads) throws Exception {
    CountDownLatch partUploads = new CountDownLatch(uploads);
    AtomicInteger aborts = new AtomicInteger();
    MockWebServer server = new MockWebServer();
    server.setDispatcher(
        new Dispatcher() {
          @Override
          public MockResponse dispatch(RecordedRequest request) throws InterruptedException {
            String path = request.getPath();
            String method = request.getMethod();
            if ("POST".equals(method) && path.contains("uploads")) {
              return new MockResponse()
                  .setResponseCode(200)
                  .setHeader("Content-Type", "application/xml")
                  .setBody(
                      "<InitiateMultipartUploadResult><Bucket>bucket</Bucket><Key>object</Key>"
                          + "<UploadId>upload-id</UploadId></InitiateMultipartUploadResult>");
            }
            if ("PUT".equals(method) && path.contains("partNumber=")) {
              // Let every part upload fail at the same moment.
              partUploads.countDown();
              partUploads.await(10, TimeUnit.SECONDS);
              return new MockResponse()
                  .setResponseCode(400)
                  .setHeader("Content-Type", "application/xml")
                  .setBody(
                      "<Error><Code>InvalidRequest</Code><Message>part rejected</Message>"
                          + "<Resource>/bucket/object</Resource><RequestId>1</RequestId></Error>");
            }
            if ("DELETE".equals(method) && path.contains("uploadId=")) {
              aborts.incrementAndGet();
              return new MockResponse().setResponseCode(204);
            }
            return new MockResponse().setResponseCode(404);
          }
        });
    server.start();
    try {
      MinioAsyncClient client =
          MinioAsyncClient.builder()
              .endpoint(server.url(""))
              .credentials("access-key", "secret-key")
              .region("us-east-1")
              .build();
      List<CompletableFuture<ObjectWriteResponse>> futures = new ArrayList<>();
      for (int i = 0; i < uploads; i++) {
        futures.add(
            client.putObject(
                PutObjectArgs.builder().bucket("bucket").object("object-" + i).stream(
                        new ByteArrayInputStream(new byte[(int) OBJECT_SIZE]),
                        OBJECT_SIZE,
                        PART_SIZE)
                    .build()));
      }
      try {
        CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]))
            .handle((result, error) -> null)
            .get(20, TimeUnit.SECONDS);
      } catch (TimeoutException e) {
        Assert.fail(
            uploads
                + " failed multipart uploads did not complete within 20 s; aborts received: "
                + aborts.get());
      }
      for (CompletableFuture<ObjectWriteResponse> future : futures) {
        Assert.assertTrue(future.isCompletedExceptionally());
      }
      Assert.assertEquals(uploads, aborts.get());
    } finally {
      server.shutdown();
    }
  }
}
