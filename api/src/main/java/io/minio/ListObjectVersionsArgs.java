/*
 * MinIO Java SDK for Amazon S3 Compatible Cloud Storage, (C) 2025 MinIO, Inc.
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

import java.util.Objects;

/** Arguments of {@link BaseS3Client#listObjectVersions}. */
public class ListObjectVersionsArgs extends BucketArgs {
  private String delimiter;
  private String encodingType;
  private Integer maxKeys;
  private String prefix;
  private String keyMarker;
  private String versionIdMarker;
  private boolean includeUserMetadata;

  protected ListObjectVersionsArgs() {}

  public ListObjectVersionsArgs(ListObjectsArgs args) {
    this.extraHeaders = args.extraHeaders();
    this.extraQueryParams = args.extraQueryParams();
    this.bucketName = args.bucket();
    this.region = args.region();
    this.delimiter = args.delimiter();
    this.encodingType = args.useUrlEncodingType() ? "url" : null;
    this.maxKeys = args.maxKeys();
    this.prefix = args.prefix();
    this.keyMarker = args.keyMarker();
    this.versionIdMarker = args.versionIdMarker();
    this.includeUserMetadata = args.includeUserMetadata();
  }

  public String delimiter() {
    return delimiter;
  }

  public String encodingType() {
    return encodingType;
  }

  public int maxKeys() {
    return maxKeys != null ? maxKeys : 1000;
  }

  public String prefix() {
    return prefix;
  }

  public String keyMarker() {
    return keyMarker;
  }

  public String versionIdMarker() {
    return versionIdMarker;
  }

  public boolean includeUserMetadata() {
    return includeUserMetadata;
  }

  public static Builder builder() {
    return new Builder();
  }

  /** Builder of {@link ListObjectVersionsArgs}. */
  public static final class Builder extends BucketArgs.Builder<Builder, ListObjectVersionsArgs> {
    public Builder delimiter(String delimiter) {
      operations.add(args -> args.delimiter = delimiter);
      return this;
    }

    public Builder encodingType(String encodingType) {
      operations.add(args -> args.encodingType = encodingType);
      return this;
    }

    public Builder maxKeys(Integer maxKeys) {
      if (maxKeys != null && maxKeys < 1) {
        throw new IllegalArgumentException("max keys must be greater than 0");
      }

      operations.add(args -> args.maxKeys = maxKeys);
      return this;
    }

    public Builder prefix(String prefix) {
      operations.add(args -> args.prefix = prefix);
      return this;
    }

    public Builder keyMarker(String keyMarker) {
      operations.add(args -> args.keyMarker = keyMarker);
      return this;
    }

    public Builder versionIdMarker(String versionIdMarker) {
      operations.add(args -> args.versionIdMarker = versionIdMarker);
      return this;
    }

    public Builder includeUserMetadata(boolean includeUserMetadata) {
      operations.add(args -> args.includeUserMetadata = includeUserMetadata);
      return this;
    }
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) return true;
    if (!(o instanceof ListObjectVersionsArgs)) return false;
    if (!super.equals(o)) return false;
    ListObjectVersionsArgs that = (ListObjectVersionsArgs) o;
    return Objects.equals(delimiter, that.delimiter)
        && Objects.equals(encodingType, that.encodingType)
        && Objects.equals(maxKeys, that.maxKeys)
        && Objects.equals(prefix, that.prefix)
        && Objects.equals(keyMarker, that.keyMarker)
        && includeUserMetadata == that.includeUserMetadata
        && Objects.equals(versionIdMarker, that.versionIdMarker);
  }

  @Override
  public int hashCode() {
    return Objects.hash(
        super.hashCode(),
        delimiter,
        encodingType,
        maxKeys,
        prefix,
        keyMarker,
        versionIdMarker,
        includeUserMetadata);
  }
}
