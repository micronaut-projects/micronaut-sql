import { Introspected } from "java:io.micronaut.core.annotation";
import type { int } from "micronaut";

@Introspected
export class Book {
    constructor(public title: string, public pages: int) {
    }
}
