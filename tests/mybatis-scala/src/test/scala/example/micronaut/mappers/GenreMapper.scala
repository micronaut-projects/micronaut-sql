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
package example.micronaut.mappers

import example.micronaut.domain.Genre
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Positive
import jakarta.validation.constraints.PositiveOrZero
import org.apache.ibatis.annotations.Delete
import org.apache.ibatis.annotations.Insert
import org.apache.ibatis.annotations.Options
import org.apache.ibatis.annotations.Param
import org.apache.ibatis.annotations.Select
import org.apache.ibatis.annotations.Update

import java.util

trait GenreMapper:

  @Select(Array("select * from genre where id=#{id}"))
  def findById(id: Long): Genre

  @Insert(Array("insert into genre(name) values(#{name})"))
  @Options(useGeneratedKeys = true, keyProperty = "id")
  def save(genre: Genre): Unit

  @Delete(Array("delete from genre where id=#{id}"))
  def deleteById(id: Long): Unit

  @Update(Array("update genre set name=#{name} where id=#{id}"))
  def update(@Param("id") id: Long, @Param("name") name: String): Unit

  @Select(Array("select * from genre"))
  def findAll(): util.List[Genre]

  @Select(Array("select * from genre order by ${sort} ${order}"))
  def findAllBySortAndOrder(
    @Param("sort") @NotNull @Pattern(regexp = "id|name") sort: String,
    @Param("order") @NotNull @Pattern(regexp = "asc|ASC|desc|DESC") order: String
  ): util.List[Genre]

  @Select(Array("select * from genre order by ${sort} ${order} limit ${offset}, ${max}"))
  def findAllByOffsetAndMaxAndSortAndOrder(
    @Param("offset") @PositiveOrZero offset: Int,
    @Param("max") @Positive max: Int,
    @Param("sort") @NotNull @Pattern(regexp = "id|name") sort: String,
    @Param("order") @NotNull @Pattern(regexp = "asc|ASC|desc|DESC") order: String
  ): util.List[Genre]

  @Select(Array("select * from genre limit ${offset}, ${max}"))
  def findAllByOffsetAndMax(
    @Param("offset") @PositiveOrZero offset: Int,
    @Param("max") @Positive max: Int
  ): util.List[Genre]
