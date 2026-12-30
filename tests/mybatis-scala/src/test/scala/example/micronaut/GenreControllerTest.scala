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
import example.micronaut.genre.GenreSaveCommand
import example.micronaut.genre.GenreUpdateCommand
import io.micronaut.core.`type`.Argument
import io.micronaut.http.HttpHeaders.LOCATION
import io.micronaut.http.HttpRequest
import io.micronaut.http.HttpResponse
import io.micronaut.http.HttpStatus.BAD_REQUEST
import io.micronaut.http.HttpStatus.CREATED
import io.micronaut.http.HttpStatus.NOT_FOUND
import io.micronaut.http.HttpStatus.NO_CONTENT
import io.micronaut.http.client.BlockingHttpClient
import io.micronaut.http.client.HttpClient
import io.micronaut.http.client.annotation.Client
import io.micronaut.http.client.exceptions.HttpClientResponseException
import io.micronaut.http.uri.UriBuilder
import io.micronaut.test.annotation.Sql
import io.micronaut.test.extensions.junit5.annotation.MicronautTest
import jakarta.inject.Inject
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

import scala.compiletime.uninitialized
import scala.jdk.CollectionConverters.*

@Sql(scripts = Array("classpath:schema.sql"))
@Sql(scripts = Array("classpath:rollback.sql"), phase = Sql.Phase.AFTER_ALL)
@MicronautTest
class GenreControllerTest:

  @Inject
  @Client("/")
  var httpClient: HttpClient = uninitialized

  @Test
  def supplyAnInvalidOrderTriggersValidationFailure(): Unit =
    val e = assertThrows(classOf[HttpClientResponseException], () => client.retrieve("/genres/list?order=foo"))
    assertEquals(BAD_REQUEST, e.getStatus)

  @Test
  def testFindNonExistingGenreReturns404(): Unit =
    val e = assertThrows(classOf[HttpClientResponseException], () => show(99))
    assertEquals(NOT_FOUND, e.getStatus)

  @Test
  def testGenreCrudOperations(): Unit =
    val devOps = saveGenre("DevOps")
    val id = saveGenre("Microservices")
    assertEquals("Microservices", show(id).name)

    assertEquals(NO_CONTENT, client.exchange(HttpRequest.PUT("/genres", GenreUpdateCommand(id, "Micro-services"))).getStatus)
    assertEquals("Micro-services", show(id).name)

    assertEquals(2, listGenres(ListingArguments()).size)
    // the query has no order, so either genre can come first
    assertEquals(1, listGenres(ListingArguments(max = 1)).size)
    assertEquals(
      List("Micro-services"),
      listGenres(ListingArguments(max = 1, order = "desc", sort = "name")).map(_.name)
    )
    assertEquals(0, listGenres(ListingArguments(max = 1, offset = 10)).size)

    // cleanup:
    for genreId <- List(devOps, id) do
      assertEquals(NO_CONTENT, client.exchange(HttpRequest.DELETE[Any](s"/genres/$genreId")).getStatus)

  private def client: BlockingHttpClient = httpClient.toBlocking

  private def listGenres(args: ListingArguments): List[Genre] =
    val request = HttpRequest.GET[Any](args.of(UriBuilder.of("/genres/list")))
    client.retrieve(request, Argument.listOf(classOf[Genre])).asScala.toList

  private def show(id: Long): Genre =
    client.retrieve(HttpRequest.GET[Any](s"/genres/$id"), classOf[Genre])

  private def saveGenre(name: String): Long =
    val response: HttpResponse[?] = client.exchange(HttpRequest.POST("/genres", GenreSaveCommand(name)))
    assertEquals(CREATED, response.getStatus)
    response.header(LOCATION).split("/genres/").last.toLong
