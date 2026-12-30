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
import example.micronaut.mappers.GenreMapper
import io.micronaut.validation.Validated
import jakarta.inject.Singleton
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull

import scala.jdk.CollectionConverters.*

@Singleton
@Validated
class GenreRepositoryImpl(genreMapper: GenreMapper) extends GenreRepository:

  override def findById(id: Long): Option[Genre] = Option(genreMapper.findById(id))

  override def save(@NotBlank name: String): Genre =
    val genre = Genre(name)
    genreMapper.save(genre)
    genre

  override def deleteById(id: Long): Unit =
    findById(id).foreach(_ => genreMapper.deleteById(id))

  override def findAll(@NotNull args: ListingArguments): List[Genre] =
    val paged = args.offset != null && args.max != null
    val sorted = args.sort != null && args.order != null
    val genres =
      if paged && sorted then
        genreMapper.findAllByOffsetAndMaxAndSortAndOrder(args.offset, args.max, args.sort, args.order)
      else if paged then genreMapper.findAllByOffsetAndMax(args.offset, args.max)
      else if sorted then genreMapper.findAllBySortAndOrder(args.sort, args.order)
      else genreMapper.findAll()
    genres.asScala.toList

  override def update(id: Long, @NotBlank name: String): Unit =
    genreMapper.update(id, name)
