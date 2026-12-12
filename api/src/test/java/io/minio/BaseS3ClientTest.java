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

import java.util.Arrays;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okio.Buffer;
import org.junit.Assert;
import org.junit.Test;

public class BaseS3ClientTest {
  private static final String NAMESPACE = " xmlns=\"http://s3.amazonaws.com/doc/2006-03-01/\"";

  private static MockResponse xmlResponse(String body) {
    MockResponse response = new MockResponse();
    response.setResponseCode(200);
    response.setHeader("Content-Type", "application/xml");
    response.setBody(new Buffer().writeUtf8(body));
    return response;
  }

  /**
   * The {@code <Location>} element of a CompleteMultipartUpload response is the URI of the created
   * object, not the region of the bucket. composeObject() is the public API going through
   * completeMultipartUpload().
   */
  @Test
  public void testCompleteMultipartUploadRegion() throws Exception {
    MockWebServer server = new MockWebServer();

    // HEAD of the source object done by composeObject() to know its size.
    MockResponse head = new MockResponse();
    head.setResponseCode(200);
    head.setHeader("Content-Length", "10");
    head.setHeader("ETag", "\"src-etag\"");
    head.setHeader("Last-Modified", "Mon, 02 Jan 2006 15:04:05 GMT");
    server.enqueue(head);

    server.enqueue(
        xmlResponse(
            "<InitiateMultipartUploadResult"
                + NAMESPACE
                + "><Bucket>dstbucket</Bucket><Key>dstobject</Key>"
                + "<UploadId>upload-id</UploadId></InitiateMultipartUploadResult>"));
    server.enqueue(
        xmlResponse(
            "<CopyPartResult"
                + NAMESPACE
                + "><LastModified>2026-01-02T15:04:05.000Z</LastModified>"
                + "<ETag>\"part-etag\"</ETag></CopyPartResult>"));
    server.enqueue(
        xmlResponse(
            "<CompleteMultipartUploadResult"
                + NAMESPACE
                + "><Location>https://dstbucket.s3.us-east-1.amazonaws.com/dstobject</Location>"
                + "<Bucket>dstbucket</Bucket><Key>dstobject</Key>"
                + "<ETag>\"dst-etag\"</ETag></CompleteMultipartUploadResult>"));
    server.start();

    try {
      MinioClient client =
          MinioClient.builder().endpoint(server.url("")).region("us-east-1").build();
      ObjectWriteResponse response =
          client.composeObject(
              ComposeObjectArgs.builder()
                  .bucket("dstbucket")
                  .object("dstobject")
                  .sources(
                      Arrays.asList(
                          SourceObject.builder()
                              .bucket("srcbucket")
                              .object("srcobject")
                              .length(5L)
                              .build()))
                  .build());

      Assert.assertEquals("us-east-1", response.region());
      Assert.assertEquals("dstbucket", response.bucket());
      Assert.assertEquals("dstobject", response.object());
      Assert.assertEquals("\"dst-etag\"", response.etag());
    } finally {
      server.shutdown();
    }
  }
}
