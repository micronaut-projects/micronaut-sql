package example.micronaut.mappers;

import org.apache.ibatis.annotations.Select;

/**
 * MyBatis implements its mappers with JDK proxies of interfaces, which Java declares.
 */
public interface GenreMapper {

    @Select("SELECT 'Horror' AS genre_name")
    String findName();
}
