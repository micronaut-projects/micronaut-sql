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

import example.micronaut.domain.Genre
import example.micronaut.mappers.GenreMapper
import jakarta.inject.Singleton
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Positive
import jakarta.validation.constraints.PositiveOrZero
import org.apache.ibatis.session.SqlSessionFactory

import java.util
import scala.util.Using

@Singleton
class GenreMapperImpl(sqlSessionFactory: SqlSessionFactory) extends GenreMapper:

  override def findById(id: Long): Genre = read(_.findById(id))

  override def save(genre: Genre): Unit = write(_.save(genre))

  override def deleteById(id: Long): Unit = write(_.deleteById(id))

  override def update(id: Long, name: String): Unit = write(_.update(id, name))

  override def findAll(): util.List[Genre] = read(_.findAll())

  override def findAllBySortAndOrder(
    @NotNull @Pattern(regexp = "id|name") sort: String,
    @NotNull @Pattern(regexp = "asc|ASC|desc|DESC") order: String
  ): util.List[Genre] =
    read(_.findAllBySortAndOrder(sort, order))

  override def findAllByOffsetAndMaxAndSortAndOrder(
    @PositiveOrZero offset: Int,
    @Positive max: Int,
    @NotNull @Pattern(regexp = "id|name") sort: String,
    @NotNull @Pattern(regexp = "asc|ASC|desc|DESC") order: String
  ): util.List[Genre] =
    read(_.findAllByOffsetAndMaxAndSortAndOrder(offset, max, sort, order))

  override def findAllByOffsetAndMax(@PositiveOrZero offset: Int, @Positive max: Int): util.List[Genre] =
    read(_.findAllByOffsetAndMax(offset, max))

  private def read[T](query: GenreMapper => T): T =
    Using.resource(sqlSessionFactory.openSession())(session => query(session.getMapper(classOf[GenreMapper])))

  private def write(statement: GenreMapper => Unit): Unit =
    Using.resource(sqlSessionFactory.openSession()): session =>
      statement(session.getMapper(classOf[GenreMapper]))
      session.commit()
