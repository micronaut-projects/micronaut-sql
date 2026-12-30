/*
 * Copyright 2017-2026 original authors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package example.micronaut

import io.micronaut.http.uri.UriBuilder
import io.micronaut.serde.annotation.Serdeable
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Positive
import jakarta.validation.constraints.PositiveOrZero
import org.jspecify.annotations.Nullable

import java.net.URI

@Serdeable
case class ListingArguments(
  @Nullable @PositiveOrZero offset: Integer = 0,
  @Nullable @Positive max: Integer = null,
  @Nullable @Pattern(regexp = "id|name") sort: String = null,
  @Nullable @Pattern(regexp = "asc|ASC|desc|DESC") order: String = null
):

  def of(uriBuilder: UriBuilder): URI =
    for (name, value) <- List("max" -> max, "order" -> order, "offset" -> offset, "sort" -> sort) if value != null do
      uriBuilder.queryParam(name, value)
    uriBuilder.build()
