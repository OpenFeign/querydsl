package com.querydsl.cassandra;

import static com.google.testing.compile.CompilationSubject.assertThat;
import static com.google.testing.compile.Compiler.javac;

import com.google.testing.compile.JavaFileObjects;
import com.querydsl.cassandra.codegen.CassandraAnnotationProcessor;
import org.junit.jupiter.api.Test;

class CassandraAnnotationProcessorTest {

  @Test
  void customNameConverterIsRejected() {
    var entity =
        JavaFileObjects.forSourceLines(
            "test.Product",
            "package test;",
            "import com.datastax.oss.driver.api.mapper.annotations.Entity;",
            "import com.datastax.oss.driver.api.mapper.annotations.NamingStrategy;",
            "import com.datastax.oss.driver.api.mapper.annotations.PartitionKey;",
            "import com.datastax.oss.driver.api.mapper.entity.naming.NameConverter;",
            "@Entity",
            "@NamingStrategy(customConverterClass = Product.Converter.class)",
            "public class Product {",
            "  public static class Converter implements NameConverter {",
            "    public String toCassandraName(String javaName) { return javaName; }",
            "  }",
            "  @PartitionKey private String id;",
            "  public String getId() { return id; }",
            "  public void setId(String id) { this.id = id; }",
            "}");

    var compilation = javac().withProcessors(new CassandraAnnotationProcessor()).compile(entity);

    assertThat(compilation).hadErrorCount(1);
    assertThat(compilation)
        .hadErrorContaining("@NamingStrategy(customConverterClass) is applied at runtime");
  }
}
