/*
 * MinIO Java SDK for Amazon S3 Compatible Cloud Storage,
 * (C) 2015, 2016, 2017 MinIO, Inc.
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

import io.minio.errors.ErrorResponseException;
import io.minio.errors.InvalidResponseException;
import io.minio.errors.MinioException;
import io.minio.messages.Item;
import io.minio.messages.ListAllMyBucketsResult;
import java.io.IOException;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import javax.crypto.KeyGenerator;
import okhttp3.OkHttpClient;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import okio.Buffer;
import org.junit.Assert;
import org.junit.Test;

public class MinioClientTest {
  private static final String CONTENT_TYPE = "Content-Type";
  private static final String CONTENT_LENGTH = "Content-Length";

  @Test(expected = NullPointerException.class)
  public void testEndpoint1() throws MinioException {
    MinioClient.builder().endpoint((String) null).build();
    Assert.fail("exception should be thrown");
  }

  @Test(expected = IllegalArgumentException.class)
  public void testEndpoint2() throws MinioException {
    MinioClient.builder().endpoint("http://play.min.io/mybucket").build();
    Assert.fail("exception should be thrown");
  }

  @Test(expected = IllegalArgumentException.class)
  public void testEndpoint3() throws MinioException {
    MinioClient.builder().endpoint("minio-.example.com").build();
    Assert.fail("exception should be thrown");
  }

  @Test(expected = IllegalArgumentException.class)
  public void testEndpoint4() throws MinioException {
    MinioClient.builder().endpoint("-minio.example.com").build();
    Assert.fail("exception should be thrown");
  }

  @Test(expected = IllegalArgumentException.class)
  public void testEndpoint5() throws MinioException {
    MinioClient.builder().endpoint("minio..example.com").build();
    Assert.fail("exception should be thrown");
  }

  @Test(expected = IllegalArgumentException.class)
  public void testEndpoint6() throws MinioException {
    MinioClient.builder().endpoint("minio._.com").build();
    Assert.fail("exception should be thrown");
  }

  @Test(expected = IllegalArgumentException.class)
  public void testEndpoint7() throws MinioException {
    MinioClient.builder().endpoint("https://s3.amazonaws.com.cn").build();
    Assert.fail("exception should be thrown");
  }

  @Test(expected = IllegalArgumentException.class)
  public void testPort1() throws MinioException {
    MinioClient.builder().endpoint("play.min.io", 0, false).build();
    Assert.fail("exception should be thrown");
  }

  @Test(expected = IllegalArgumentException.class)
  public void testPort2() throws MinioException {
    MinioClient.builder().endpoint("play.min.io", 70000, false).build();
    Assert.fail("exception should be thrown");
  }

  @Test
  public void testAwsEndpoints()
      throws NoSuchAlgorithmException, IOException, InvalidKeyException, MinioException {
    MinioClient client = null;
    String url = null;

    // virtual-style checks.
    client = MinioClient.builder().endpoint("https://s3.amazonaws.com").build();
    url =
        client.getPresignedObjectUrl(
            GetPresignedObjectUrlArgs.builder()
                .method(Http.Method.GET)
                .bucket("mybucket")
                .object("myobject")
                .build());
    Assert.assertEquals(
        "https://mybucket.s3.us-east-1.amazonaws.com/myobject", url.split("\\?")[0]);

    client =
        MinioClient.builder()
            .endpoint("https://s3.us-east-2.amazonaws.com")
            .credentials("myaccesskey", "mysecretkey")
            .build();
    url =
        client.getPresignedObjectUrl(
            GetPresignedObjectUrlArgs.builder()
                .method(Http.Method.GET)
                .bucket("mybucket")
                .object("myobject")
                .build());
    Assert.assertEquals(
        "https://mybucket.s3.us-east-2.amazonaws.com/myobject", url.split("\\?")[0]);

    client = MinioClient.builder().endpoint("https://s3-accelerate.amazonaws.com").build();
    url =
        client.getPresignedObjectUrl(
            GetPresignedObjectUrlArgs.builder()
                .method(Http.Method.GET)
                .bucket("mybucket")
                .object("myobject")
                .build());
    Assert.assertEquals(
        "https://mybucket.s3-accelerate.amazonaws.com/myobject", url.split("\\?")[0]);

    client =
        MinioClient.builder()
            .endpoint("https://s3.dualstack.ca-central-1.amazonaws.com")
            .credentials("myaccesskey", "mysecretkey")
            .build();
    url =
        client.getPresignedObjectUrl(
            GetPresignedObjectUrlArgs.builder()
                .method(Http.Method.GET)
                .bucket("mybucket")
                .object("myobject")
                .build());
    Assert.assertEquals(
        "https://mybucket.s3.dualstack.ca-central-1.amazonaws.com/myobject", url.split("\\?")[0]);

    client =
        MinioClient.builder().endpoint("https://s3-accelerate.dualstack.amazonaws.com").build();
    url =
        client.getPresignedObjectUrl(
            GetPresignedObjectUrlArgs.builder()
                .method(Http.Method.GET)
                .bucket("mybucket")
                .object("myobject")
                .build());
    Assert.assertEquals(
        "https://mybucket.s3-accelerate.dualstack.amazonaws.com/myobject", url.split("\\?")[0]);

    // path-style checks.
    client = MinioClient.builder().endpoint("https://s3.amazonaws.com").build();
    client.disableVirtualStyleEndpoint();
    url =
        client.getPresignedObjectUrl(
            GetPresignedObjectUrlArgs.builder()
                .method(Http.Method.GET)
                .bucket("mybucket")
                .object("myobject")
                .build());
    Assert.assertEquals(
        "https://s3.us-east-1.amazonaws.com/mybucket/myobject", url.split("\\?")[0]);

    client =
        MinioClient.builder()
            .endpoint("https://s3.us-east-2.amazonaws.com")
            .credentials("myaccesskey", "mysecretkey")
            .build();
    client.disableVirtualStyleEndpoint();
    url =
        client.getPresignedObjectUrl(
            GetPresignedObjectUrlArgs.builder()
                .method(Http.Method.GET)
                .bucket("mybucket")
                .object("myobject")
                .build());
    Assert.assertEquals(
        "https://s3.us-east-2.amazonaws.com/mybucket/myobject", url.split("\\?")[0]);

    client = MinioClient.builder().endpoint("https://s3-accelerate.amazonaws.com").build();
    client.disableVirtualStyleEndpoint();
    url =
        client.getPresignedObjectUrl(
            GetPresignedObjectUrlArgs.builder()
                .method(Http.Method.GET)
                .bucket("mybucket")
                .object("myobject")
                .build());
    Assert.assertEquals(
        "https://s3-accelerate.amazonaws.com/mybucket/myobject", url.split("\\?")[0]);

    client =
        MinioClient.builder()
            .endpoint("https://s3.dualstack.ca-central-1.amazonaws.com")
            .credentials("myaccesskey", "mysecretkey")
            .build();
    client.disableVirtualStyleEndpoint();
    url =
        client.getPresignedObjectUrl(
            GetPresignedObjectUrlArgs.builder()
                .method(Http.Method.GET)
                .bucket("mybucket")
                .object("myobject")
                .build());
    Assert.assertEquals(
        "https://s3.dualstack.ca-central-1.amazonaws.com/mybucket/myobject", url.split("\\?")[0]);

    client =
        MinioClient.builder().endpoint("https://s3-accelerate.dualstack.amazonaws.com").build();
    client.disableVirtualStyleEndpoint();
    url =
        client.getPresignedObjectUrl(
            GetPresignedObjectUrlArgs.builder()
                .method(Http.Method.GET)
                .bucket("mybucket")
                .object("myobject")
                .build());
    Assert.assertEquals(
        "https://s3-accelerate.dualstack.amazonaws.com/mybucket/myobject", url.split("\\?")[0]);

    // China region.
    // virtual-style checks.
    client =
        MinioClient.builder()
            .endpoint("https://s3.cn-north-1.amazonaws.com.cn")
            .credentials("myaccesskey", "mysecretkey")
            .build();
    url =
        client.getPresignedObjectUrl(
            GetPresignedObjectUrlArgs.builder()
                .method(Http.Method.GET)
                .bucket("mybucket")
                .object("myobject")
                .build());
    Assert.assertEquals(
        "https://mybucket.s3.cn-north-1.amazonaws.com.cn/myobject", url.split("\\?")[0]);

    client =
        MinioClient.builder()
            .endpoint("https://s3-accelerate.amazonaws.com.cn")
            .region("cn-north-1")
            .build();
    url =
        client.getPresignedObjectUrl(
            GetPresignedObjectUrlArgs.builder()
                .method(Http.Method.GET)
                .bucket("mybucket")
                .object("myobject")
                .build());
    Assert.assertEquals(
        "https://mybucket.s3-accelerate.amazonaws.com.cn/myobject", url.split("\\?")[0]);

    client =
        MinioClient.builder()
            .endpoint("https://s3.dualstack.cn-northwest-1.amazonaws.com.cn")
            .credentials("myaccesskey", "mysecretkey")
            .build();
    url =
        client.getPresignedObjectUrl(
            GetPresignedObjectUrlArgs.builder()
                .method(Http.Method.GET)
                .bucket("mybucket")
                .object("myobject")
                .build());
    Assert.assertEquals(
        "https://mybucket.s3.dualstack.cn-northwest-1.amazonaws.com.cn/myobject",
        url.split("\\?")[0]);

    client =
        MinioClient.builder()
            .endpoint("https://s3-accelerate.dualstack.amazonaws.com.cn")
            .region("cn-north-1")
            .build();
    url =
        client.getPresignedObjectUrl(
            GetPresignedObjectUrlArgs.builder()
                .method(Http.Method.GET)
                .bucket("mybucket")
                .object("myobject")
                .build());
    Assert.assertEquals(
        "https://mybucket.s3-accelerate.dualstack.amazonaws.com.cn/myobject", url.split("\\?")[0]);

    // path-style checks.
    client =
        MinioClient.builder()
            .endpoint("https://s3.cn-north-1.amazonaws.com.cn")
            .credentials("myaccesskey", "mysecretkey")
            .build();
    client.disableVirtualStyleEndpoint();
    url =
        client.getPresignedObjectUrl(
            GetPresignedObjectUrlArgs.builder()
                .method(Http.Method.GET)
                .bucket("mybucket")
                .object("myobject")
                .build());
    Assert.assertEquals(
        "https://s3.cn-north-1.amazonaws.com.cn/mybucket/myobject", url.split("\\?")[0]);

    client =
        MinioClient.builder()
            .endpoint("https://s3-accelerate.amazonaws.com.cn")
            .region("cn-north-1")
            .build();
    client.disableVirtualStyleEndpoint();
    url =
        client.getPresignedObjectUrl(
            GetPresignedObjectUrlArgs.builder()
                .method(Http.Method.GET)
                .bucket("mybucket")
                .object("myobject")
                .build());
    Assert.assertEquals(
        "https://s3-accelerate.amazonaws.com.cn/mybucket/myobject", url.split("\\?")[0]);

    client =
        MinioClient.builder()
            .endpoint("https://s3.dualstack.cn-northwest-1.amazonaws.com.cn")
            .credentials("myaccesskey", "mysecretkey")
            .build();
    client.disableVirtualStyleEndpoint();
    url =
        client.getPresignedObjectUrl(
            GetPresignedObjectUrlArgs.builder()
                .method(Http.Method.GET)
                .bucket("mybucket")
                .object("myobject")
                .build());
    Assert.assertEquals(
        "https://s3.dualstack.cn-northwest-1.amazonaws.com.cn/mybucket/myobject",
        url.split("\\?")[0]);

    client =
        MinioClient.builder()
            .endpoint("https://s3-accelerate.dualstack.amazonaws.com.cn")
            .region("cn-north-1")
            .build();
    client.disableVirtualStyleEndpoint();
    url =
        client.getPresignedObjectUrl(
            GetPresignedObjectUrlArgs.builder()
                .method(Http.Method.GET)
                .bucket("mybucket")
                .object("myobject")
                .build());
    Assert.assertEquals(
        "https://s3-accelerate.dualstack.amazonaws.com.cn/mybucket/myobject", url.split("\\?")[0]);

    // ELB endpoint checks. The region is the label before ".elb.amazonaws.com". The host is used
    // verbatim in path-style, so the region reaches the request only through the SigV4 credential
    // scope; splitting the host with a limit of 1 returns it unsplit and yields "com".
    client =
        MinioClient.builder()
            .endpoint("https://my-lb-1234567890.us-east-1.elb.amazonaws.com")
            .credentials("myaccesskey", "mysecretkey")
            .build();
    url =
        client.getPresignedObjectUrl(
            GetPresignedObjectUrlArgs.builder()
                .method(Http.Method.GET)
                .bucket("mybucket")
                .object("myobject")
                .build());
    Assert.assertEquals(
        "https://my-lb-1234567890.us-east-1.elb.amazonaws.com/mybucket/myobject",
        url.split("\\?")[0]);
    Assert.assertTrue(
        "us-east-1 credential scope expected in " + url,
        url.contains("%2Fus-east-1%2Fs3%2Faws4_request"));

    client =
        MinioClient.builder()
            .endpoint("https://my-lb-1234567890.eu-west-2.elb.amazonaws.com")
            .credentials("myaccesskey", "mysecretkey")
            .build();
    url =
        client.getPresignedObjectUrl(
            GetPresignedObjectUrlArgs.builder()
                .method(Http.Method.GET)
                .bucket("mybucket")
                .object("myobject")
                .build());
    Assert.assertEquals(
        "https://my-lb-1234567890.eu-west-2.elb.amazonaws.com/mybucket/myobject",
        url.split("\\?")[0]);
    Assert.assertTrue(
        "eu-west-2 credential scope expected in " + url,
        url.contains("%2Feu-west-2%2Fs3%2Faws4_request"));

    client =
        MinioClient.builder()
            .endpoint("https://lb.ap-southeast-1.elb.amazonaws.com")
            .credentials("myaccesskey", "mysecretkey")
            .build();
    url =
        client.getPresignedObjectUrl(
            GetPresignedObjectUrlArgs.builder()
                .method(Http.Method.GET)
                .bucket("mybucket")
                .object("myobject")
                .build());
    Assert.assertEquals(
        "https://lb.ap-southeast-1.elb.amazonaws.com/mybucket/myobject", url.split("\\?")[0]);
    Assert.assertTrue(
        "ap-southeast-1 credential scope expected in " + url,
        url.contains("%2Fap-southeast-1%2Fs3%2Faws4_request"));
  }

  @Test
  public void testCustomHttpClientClose() throws Exception {
    OkHttpClient httpClient = new OkHttpClient().newBuilder().build();
    Assert.assertFalse(httpClient.dispatcher().executorService().isShutdown());

    MinioClient clientThatDoesntCloseHttpClient =
        MinioClient.builder().endpoint("https://s3.amazonaws.com").httpClient(httpClient).build();
    clientThatDoesntCloseHttpClient.close();
    Assert.assertFalse(httpClient.dispatcher().executorService().isShutdown());

    MinioClient clientThatClosesHttpClient =
        MinioClient.builder()
            .endpoint("https://s3.amazonaws.com")
            .httpClient(httpClient, true)
            .build();
    clientThatClosesHttpClient.close();
    Assert.assertTrue(httpClient.dispatcher().executorService().isShutdown());
  }

  @Test(expected = NullPointerException.class)
  public void testBucketName1()
      throws NoSuchAlgorithmException, IOException, InvalidKeyException, MinioException {
    StatObjectArgs.builder().bucket(null);
    Assert.fail("exception should be thrown");
  }

  @Test(expected = IllegalArgumentException.class)
  public void testBucketName2()
      throws NoSuchAlgorithmException, IOException, InvalidKeyException, MinioException {
    StatObjectArgs.builder().bucket("");
    Assert.fail("exception should be thrown");
  }

  @Test(expected = IllegalArgumentException.class)
  public void testBucketName3()
      throws NoSuchAlgorithmException, IOException, InvalidKeyException, MinioException {
    StatObjectArgs.builder().bucket("a");
    Assert.fail("exception should be thrown");
  }

  @Test(expected = IllegalArgumentException.class)
  public void testBucketName4()
      throws NoSuchAlgorithmException, IOException, InvalidKeyException, MinioException {
    StatObjectArgs.builder()
        .bucket("abcdefghijklmnopqrstuvwxyz0123456789abcdefghijklmnopqrstuvwxyz0123456789");
    Assert.fail("exception should be thrown");
  }

  @Test(expected = IllegalArgumentException.class)
  public void testBucketName5()
      throws NoSuchAlgorithmException, IOException, InvalidKeyException, MinioException {
    StatObjectArgs.builder().bucket("a..b");
    Assert.fail("exception should be thrown");
  }

  @Test(expected = IllegalArgumentException.class)
  public void testBucketName6()
      throws NoSuchAlgorithmException, IOException, InvalidKeyException, MinioException {
    StatObjectArgs.builder().bucket("a_b");
    Assert.fail("exception should be thrown");
  }

  @Test(expected = IllegalArgumentException.class)
  public void testBucketName7()
      throws NoSuchAlgorithmException, IOException, InvalidKeyException, MinioException {
    StatObjectArgs.builder().bucket("a#b");
    Assert.fail("exception should be thrown");
  }

  @Test(expected = NullPointerException.class)
  public void testObjectName1()
      throws NoSuchAlgorithmException, IOException, InvalidKeyException, MinioException {
    StatObjectArgs.builder().object(null);
    Assert.fail("exception should be thrown");
  }

  @Test(expected = IllegalArgumentException.class)
  public void testObjectName2()
      throws NoSuchAlgorithmException, IOException, InvalidKeyException, MinioException {
    StatObjectArgs.builder().object("");
    Assert.fail("exception should be thrown");
  }

  @Test(expected = IllegalArgumentException.class)
  public void testObjectName3()
      throws NoSuchAlgorithmException, IOException, InvalidKeyException, MinioException {
    StatObjectArgs.builder().object("a/./b");
    Assert.fail("exception should be thrown");
  }

  @Test(expected = IllegalArgumentException.class)
  public void testObjectName4()
      throws NoSuchAlgorithmException, IOException, InvalidKeyException, MinioException {
    StatObjectArgs.builder().object("a/../b");
    Assert.fail("exception should be thrown");
  }

  @Test(expected = IllegalArgumentException.class)
  public void testReadSse1()
      throws NoSuchAlgorithmException, IOException, InvalidKeyException, MinioException {
    KeyGenerator keyGen = KeyGenerator.getInstance("AES");
    keyGen.init(256);
    MinioClient client = MinioClient.builder().endpoint("http://play.min.io:9000").build();
    client.statObject(
        StatObjectArgs.builder()
            .bucket("mybucket")
            .object("myobject")
            .ssec(new ServerSideEncryption.CustomerKey(keyGen.generateKey()))
            .build());
    Assert.fail("exception should be thrown");
  }

  @Test(expected = IllegalArgumentException.class)
  public void testWriteSse1()
      throws NoSuchAlgorithmException, IOException, InvalidKeyException, MinioException {
    MinioClient client = MinioClient.builder().endpoint("http://play.min.io:9000").build();
    KeyGenerator keyGen = KeyGenerator.getInstance("AES");
    keyGen.init(256);
    client.putObject(
        PutObjectArgs.builder()
            .bucket("mybucket")
            .object("myobject")
            .data(new byte[0], 0)
            .sse(new ServerSideEncryption.CustomerKey(keyGen.generateKey()))
            .build());
    Assert.fail("exception should be thrown");
  }

  @Test(expected = IllegalArgumentException.class)
  public void testWriteSse2()
      throws NoSuchAlgorithmException, IOException, InvalidKeyException, MinioException {
    MinioClient client = MinioClient.builder().endpoint("http://play.min.io:9000").build();
    Map<String, String> myContext = new HashMap<>();
    myContext.put("key1", "value1");
    client.putObject(
        PutObjectArgs.builder()
            .bucket("mybucket")
            .object("myobject")
            .data(new byte[0], 0)
            .sse(new ServerSideEncryption.KMS("keyId", myContext))
            .build());
    Assert.fail("exception should be thrown");
  }

  @Test(expected = InvalidResponseException.class)
  public void testInvalidResponse1()
      throws NoSuchAlgorithmException, IOException, InvalidKeyException, MinioException {
    MockWebServer server = new MockWebServer();
    MockResponse response = new MockResponse();
    response.setResponseCode(403);
    response.setHeader(CONTENT_LENGTH, "13");
    response.setBody(new Buffer().writeUtf8("<html></html>"));
    server.enqueue(response);
    server.start();

    MinioClient client = MinioClient.builder().endpoint(server.url("")).build();
    client.listBuckets();
    Assert.fail("exception should be thrown");
  }

  @Test(expected = InvalidResponseException.class)
  public void testInvalidResponse2()
      throws NoSuchAlgorithmException, IOException, InvalidKeyException, MinioException {
    MockWebServer server = new MockWebServer();
    MockResponse response = new MockResponse();
    response.setResponseCode(403);
    response.setHeader(CONTENT_LENGTH, "13");
    response.setHeader(CONTENT_TYPE, "application/html");
    response.setBody(new Buffer().writeUtf8("<html></html>"));
    server.enqueue(response);
    server.start();

    MinioClient client = MinioClient.builder().endpoint(server.url("")).build();
    client.listBuckets();
    Assert.fail("exception should be thrown");
  }

  @Test(expected = InvalidResponseException.class)
  public void testInvalidResponse3()
      throws NoSuchAlgorithmException, IOException, InvalidKeyException, MinioException {
    MockWebServer server = new MockWebServer();
    MockResponse response = new MockResponse();
    response.setResponseCode(403);
    response.setHeader(CONTENT_LENGTH, "13");
    response.setHeader(CONTENT_TYPE, "application/html;utf-8");
    response.setBody(new Buffer().writeUtf8("<html></html>"));
    server.enqueue(response);
    server.start();

    MinioClient client = MinioClient.builder().endpoint(server.url("")).build();
    client.listBuckets();
    Assert.fail("exception should be thrown");
  }

  @Test(expected = InvalidResponseException.class)
  public void testInvalidResponse4()
      throws NoSuchAlgorithmException, IOException, InvalidKeyException, MinioException {
    MockWebServer server = new MockWebServer();
    MockResponse response = new MockResponse();
    response.setResponseCode(403);
    response.setHeader(CONTENT_LENGTH, "0");
    response.setHeader(CONTENT_TYPE, "application/xml;utf-8");
    response.setBody(new Buffer().writeUtf8(""));
    server.enqueue(response);
    server.start();

    MinioClient client = MinioClient.builder().endpoint(server.url("")).build();
    client.listBuckets();
    Assert.fail("exception should be thrown");
  }

  @Test(expected = IllegalArgumentException.class)
  public void testMakeBucketRegionConflicts()
      throws NoSuchAlgorithmException, IOException, InvalidKeyException, MinioException {
    MinioClient client =
        MinioClient.builder()
            .endpoint("http://play.min.io:9000")
            .credentials("foo", "bar")
            .region("us-east-1")
            .build();
    client.makeBucket(MakeBucketArgs.builder().bucket("mybucket").region("us-west-2").build());
    Assert.fail("exception should be thrown");
  }

  @Test
  public void testStatusRetryInterceptor()
      throws NoSuchAlgorithmException, IOException, InvalidKeyException, MinioException {
    MockWebServer server = new MockWebServer();
    server.enqueue(new MockResponse().setResponseCode(408)); // OkHttp itself retries.
    server.enqueue(new MockResponse().setResponseCode(429));
    server.enqueue(new MockResponse().setResponseCode(504));
    server.enqueue(
        new MockResponse()
            .setResponseCode(200)
            .setHeader(CONTENT_LENGTH, "211")
            .setBody(
                new Buffer()
                    .writeUtf8(
                        "<ListAllMyBucketsResult><Buckets><Bucket><CreationDate>2019-12-11T23:32:47Z</CreationDate><Name>amzn-s3-demo-bucket</Name></Bucket></Buckets><Owner><ID>AIDACKCEVSQ6C2EXAMPLE</ID></Owner></ListAllMyBucketsResult>")));
    server.start();

    MinioClient client = MinioClient.builder().endpoint(server.url("")).build();
    List<ListAllMyBucketsResult.Bucket> buckets = client.listBuckets();
    for (ListAllMyBucketsResult.Bucket bucket : buckets) {
      Assert.assertEquals("amzn-s3-demo-bucket", bucket.name());
    }
  }

  @Test(expected = ErrorResponseException.class)
  public void testSetRetryDisable()
      throws NoSuchAlgorithmException, IOException, InvalidKeyException, MinioException {
    MockWebServer server = new MockWebServer();
    server.enqueue(
        new MockResponse()
            .setResponseCode(500)
            .setHeader(CONTENT_TYPE, "application/xml;utf-8")
            .setHeader(CONTENT_LENGTH, "211")
            .setBody(
                new Buffer()
                    .writeUtf8(
                        "<Error><Code>InternalError</Code><Message>An internal error occurred. Try again.</Message></Error>")));
    server.start();
    MinioClient client = MinioClient.builder().endpoint(server.url("")).build();
    client.setRetry(Collections.singleton(500), 100L, 1);
    client.listBuckets();
    Assert.fail("exception should be thrown");
  }

  @Test
  public void testListObjectVersionsWithUserMetadata() throws Exception {
    MockWebServer server = new MockWebServer();
    server.enqueue(
        new MockResponse()
            .setResponseCode(200)
            .setHeader(CONTENT_TYPE, "application/xml")
            .setBody(
                new Buffer()
                    .writeUtf8(
                        "<ListVersionsResult xmlns=\"http://s3.amazonaws.com/doc/2006-03-01/\">"
                            + "<Name>mybucket</Name><Prefix></Prefix><KeyMarker></KeyMarker>"
                            + "<VersionIdMarker></VersionIdMarker><MaxKeys>1000</MaxKeys>"
                            + "<IsTruncated>true</IsTruncated>"
                            + "<NextKeyMarker>object1</NextKeyMarker>"
                            + "<NextVersionIdMarker>v1</NextVersionIdMarker>"
                            + "<Version><Key>object1</Key><VersionId>v1</VersionId>"
                            + "<IsLatest>true</IsLatest>"
                            + "<LastModified>2024-01-01T00:00:00.000Z</LastModified>"
                            + "<ETag>&quot;etag1&quot;</ETag><Size>10</Size>"
                            + "<UserMetadata><X-Amz-Meta-Foo>bar</X-Amz-Meta-Foo></UserMetadata>"
                            + "</Version></ListVersionsResult>")));
    server.enqueue(
        new MockResponse()
            .setResponseCode(200)
            .setHeader(CONTENT_TYPE, "application/xml")
            .setBody(
                new Buffer()
                    .writeUtf8(
                        "<ListVersionsResult xmlns=\"http://s3.amazonaws.com/doc/2006-03-01/\">"
                            + "<Name>mybucket</Name><Prefix></Prefix>"
                            + "<KeyMarker>object1</KeyMarker><VersionIdMarker>v1</VersionIdMarker>"
                            + "<MaxKeys>1000</MaxKeys><IsTruncated>false</IsTruncated>"
                            + "<Version><Key>object1</Key><VersionId>v2</VersionId>"
                            + "<IsLatest>false</IsLatest>"
                            + "<LastModified>2024-01-02T00:00:00.000Z</LastModified>"
                            + "<ETag>&quot;etag2&quot;</ETag><Size>20</Size>"
                            + "<UserMetadata><X-Amz-Meta-Foo>baz</X-Amz-Meta-Foo>"
                            + "<X-Amz-Meta-Num>2</X-Amz-Meta-Num></UserMetadata></Version>"
                            + "<DeleteMarker><Key>object2</Key><VersionId>v3</VersionId>"
                            + "<IsLatest>true</IsLatest>"
                            + "<LastModified>2024-01-03T00:00:00.000Z</LastModified>"
                            + "<UserMetadata><X-Amz-Meta-Foo>qux</X-Amz-Meta-Foo></UserMetadata>"
                            + "</DeleteMarker></ListVersionsResult>")));
    server.start();

    MinioClient client = MinioClient.builder().endpoint(server.url("")).build();
    List<Item> items = new ArrayList<>();
    for (Result<Item> result :
        client.listObjects(
            ListObjectsArgs.builder()
                .bucket("mybucket")
                .includeVersions(true)
                .includeUserMetadata(true)
                .build())) {
      items.add(result.get());
    }

    Assert.assertEquals(3, items.size());

    Assert.assertEquals("object1", items.get(0).objectName());
    Assert.assertEquals("v1", items.get(0).versionId());
    Assert.assertEquals(
        Collections.singletonMap("X-Amz-Meta-Foo", "bar"), items.get(0).userMetadata());

    Assert.assertEquals("object1", items.get(1).objectName());
    Assert.assertEquals("v2", items.get(1).versionId());
    Map<String, String> metadata = new HashMap<>();
    metadata.put("X-Amz-Meta-Foo", "baz");
    metadata.put("X-Amz-Meta-Num", "2");
    Assert.assertEquals(metadata, items.get(1).userMetadata());

    Assert.assertEquals("object2", items.get(2).objectName());
    Assert.assertTrue(items.get(2).isDeleteMarker());
    Assert.assertEquals(
        Collections.singletonMap("X-Amz-Meta-Foo", "qux"), items.get(2).userMetadata());

    // Both pages must be requested from the versions-and-metadata route.
    Assert.assertEquals(2, server.getRequestCount());
    RecordedRequest request1 = server.takeRequest(5, TimeUnit.SECONDS);
    RecordedRequest request2 = server.takeRequest(5, TimeUnit.SECONDS);
    Assert.assertNotNull(request1);
    Assert.assertNotNull(request2);
    Assert.assertEquals("/mybucket", request1.getRequestUrl().encodedPath());
    Assert.assertTrue(request1.getRequestUrl().queryParameterNames().contains("versions"));
    Assert.assertEquals("true", request1.getRequestUrl().queryParameter("metadata"));
    Assert.assertNull(request1.getRequestUrl().queryParameter("key-marker"));
    Assert.assertNull(request1.getRequestUrl().queryParameter("version-id-marker"));
    Assert.assertEquals("/mybucket", request2.getRequestUrl().encodedPath());
    Assert.assertTrue(request2.getRequestUrl().queryParameterNames().contains("versions"));
    Assert.assertEquals("true", request2.getRequestUrl().queryParameter("metadata"));
    Assert.assertEquals("object1", request2.getRequestUrl().queryParameter("key-marker"));
    Assert.assertEquals("v1", request2.getRequestUrl().queryParameter("version-id-marker"));

    server.shutdown();
  }

  @Test(expected = IllegalArgumentException.class)
  public void testListObjectsV1RejectsUserMetadata() {
    ListObjectsArgs.builder()
        .bucket("mybucket")
        .useApiVersion1(true)
        .includeUserMetadata(true)
        .build();
    Assert.fail("exception should be thrown");
  }
}
