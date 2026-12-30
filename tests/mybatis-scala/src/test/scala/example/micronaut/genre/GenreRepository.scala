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
package example.micronaut.genre

import example.micronaut.ListingArguments
import example.micronaut.domain.Genre
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull

trait GenreRepository:

  def findById(id: Long): Option[Genre]

  def save(@NotBlank name: String): Genre

  def deleteById(id: Long): Unit

  def findAll(@NotNull args: ListingArguments): List[Genre]

  def update(id: Long, @NotBlank name: String): Unit
