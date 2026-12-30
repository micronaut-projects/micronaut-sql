// tag::imports[]
import { GenreMapper } from "java:example.micronaut.mappers";
import { MyBatisConfigurationCustomizer, MyBatisMapperScan } from "java:io.micronaut.configuration.mybatis";
import { Named, Singleton } from "java:jakarta.inject";
import { Configuration } from "java:org.apache.ibatis.session";
// end::imports[]

// tag::clazz[]
@MyBatisMapperScan({ mappers: GenreMapper })
@Named("default")
@Singleton
export class CustomConfigurationCustomizer implements MyBatisConfigurationCustomizer {

    customize(configuration: Configuration): void {
        configuration.setMapUnderscoreToCamelCase(true);
    }
}
// end::clazz[]
