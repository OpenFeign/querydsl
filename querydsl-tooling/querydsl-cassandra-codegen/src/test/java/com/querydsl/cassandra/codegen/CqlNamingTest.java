package com.querydsl.cassandra.codegen;

import static org.assertj.core.api.Assertions.assertThat;

import com.datastax.oss.driver.api.mapper.entity.naming.NamingConvention;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class CqlNamingTest {

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      value = {
        "CASE_INSENSITIVE       | productId | productId",
        "EXACT_CASE             | productId | \"productId\"",
        "LOWER_CAMEL_CASE       | ProductId | \"productId\"",
        "UPPER_CAMEL_CASE       | productId | \"ProductId\"",
        "SNAKE_CASE_INSENSITIVE | productId | product_id",
        "SNAKE_CASE_INSENSITIVE | product   | product",
        "UPPER_SNAKE_CASE       | productId | \"PRODUCT_ID\"",
        "UPPER_CASE             | productId | \"PRODUCTID\""
      })
  void convertsLikeTheMapper(NamingConvention convention, String javaName, String cqlName) {
    assertThat(CqlNaming.toCqlName(javaName, convention)).isEqualTo(cqlName);
  }
}
