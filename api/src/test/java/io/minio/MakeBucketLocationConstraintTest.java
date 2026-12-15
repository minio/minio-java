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

import io.minio.messages.Tags;
import java.util.Collections;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import org.junit.Assert;
import org.junit.Test;

public class MakeBucketLocationConstraintTest {
  @Test
  public void testMakeBucketInUsEast1SendsNoLocationConstraint() throws Exception {
    Assert.assertEquals(
        "", captureMakeBucketBody(MakeBucketArgs.builder().bucket("bucket").region("us-east-1")));
  }

  @Test
  public void testMakeBucketWithoutRegionSendsNoLocationConstraint() throws Exception {
    Assert.assertEquals("", captureMakeBucketBody(MakeBucketArgs.builder().bucket("bucket")));
  }

  @Test
  public void testMakeBucketInUsEast1WithTagsOmitsOnlyLocationConstraint() throws Exception {
    String body =
        captureMakeBucketBody(
            MakeBucketArgs.builder()
                .bucket("bucket")
                .region("us-east-1")
                .tags(Tags.newBucketTags(Collections.singletonMap("key", "value"))));
    Assert.assertFalse(body, body.contains("LocationConstraint"));
    Assert.assertTrue(body, body.contains("<Key>key</Key>"));
    Assert.assertTrue(body, body.contains("<Value>value</Value>"));
  }

  @Test
  public void testMakeBucketInOtherRegionStillSendsLocationConstraint() throws Exception {
    String body =
        captureMakeBucketBody(MakeBucketArgs.builder().bucket("bucket").region("eu-west-1"));
    Assert.assertTrue(body, body.contains("<LocationConstraint>eu-west-1</LocationConstraint>"));
  }

  private static String captureMakeBucketBody(MakeBucketArgs.Builder args) throws Exception {
    MockWebServer server = new MockWebServer();
    server.enqueue(new MockResponse().setResponseCode(200));
    server.start();
    try {
      MinioClient client =
          MinioClient.builder()
              .endpoint(server.url(""))
              .credentials("access-key", "secret-key")
              .build();
      client.makeBucket(args.build());
      RecordedRequest request = server.takeRequest();
      Assert.assertEquals("PUT", request.getMethod());
      return request.getBody().readUtf8();
    } finally {
      server.shutdown();
    }
  }
}
