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

import example.micronaut.domain.Genre
import example.micronaut.genre.GenreRepository
import example.micronaut.genre.GenreSaveCommand
import example.micronaut.genre.GenreUpdateCommand
import io.micronaut.http.HttpHeaders
import io.micronaut.http.HttpResponse
import io.micronaut.http.annotation.Body
import io.micronaut.http.annotation.Controller
import io.micronaut.http.annotation.Delete
import io.micronaut.http.annotation.Get
import io.micronaut.http.annotation.Post
import io.micronaut.http.annotation.Put
import jakarta.validation.Valid

import java.net.URI
import java.util.Optional
import scala.jdk.OptionConverters.*

@Controller("/genres")
class GenreController(genreRepository: GenreRepository):

  @Get("/{id}")
  def show(id: Long): Optional[Genre] = genreRepository.findById(id).toJava

  @Put
  def update(@Body @Valid command: GenreUpdateCommand): HttpResponse[?] =
    genreRepository.update(command.id, command.name)
    HttpResponse.noContent().header(HttpHeaders.LOCATION, location(command.id).getPath)

  @Get("/list{?args*}")
  def list(@Valid args: ListingArguments): List[Genre] = genreRepository.findAll(args)

  @Post
  def save(@Body @Valid command: GenreSaveCommand): HttpResponse[Genre] =
    val genre = genreRepository.save(command.name)
    HttpResponse.created(genre).headers(headers => headers.location(location(genre.id)))

  @Delete("/{id}")
  def delete(id: Long): HttpResponse[?] =
    genreRepository.deleteById(id)
    HttpResponse.noContent()

  private def location(id: Long): URI = URI.create(s"/genres/$id")
