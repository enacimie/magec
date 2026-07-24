package com.simploid.dsl.schema

import java.io.InputStream

class SchemaLoader {
    fun loadSchema(): InputStream {
        return requireNotNull(
            javaClass.classLoader.getResourceAsStream("schemas/appspec-v1.json")
        ) { "Schema file appspec-v1.json not found in classpath" }
    }
}