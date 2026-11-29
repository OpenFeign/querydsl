package com.querydsl.cassandra.codegen;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class CassandraEntitySerializerTest {

  @Test
  void javaStringLiteralsEscapeQuotesAndControlCharacters() {
    assertThat(CassandraEntitySerializer.toJavaStringLiteral("\"Quoted\"\\x"))
        .isEqualTo("\"\\\"Quoted\\\"\\\\x\"");
    assertThat(CassandraEntitySerializer.toJavaStringLiteral("a\nb\rc\td\u0001"))
        .isEqualTo("\"a\\nb\\rc\\td\\u0001\"");
  }
}
