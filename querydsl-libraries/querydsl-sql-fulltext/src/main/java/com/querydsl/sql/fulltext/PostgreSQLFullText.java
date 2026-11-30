/*
 * Copyright 2015, The Querydsl Team (http://www.querydsl.com/team)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 * http://www.apache.org/licenses/LICENSE-2.0
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.querydsl.sql.fulltext;

import com.querydsl.core.types.Expression;
import com.querydsl.core.types.dsl.Expressions;
import com.querydsl.core.types.dsl.StringExpression;
import java.util.regex.Pattern;

/**
 * {@code PostgreSQLFullText} creates PostgreSQL full-text search expressions. Use it with {@link
 * PostgreSQLFullTextTemplates}.
 *
 * <p>The text configuration ({@code regconfig}) must be a plain or schema-qualified name such as
 * {@code english} or {@code public.my_config}. It is written into the statement as a literal, so
 * that the query can use an expression index such as {@code to_tsvector('english', body)}. Search
 * text is always bound as a statement parameter.
 */
public final class PostgreSQLFullText {

  private static final Pattern REGCONFIG_NAME =
      Pattern.compile("[A-Za-z_][A-Za-z0-9_]*(\\.[A-Za-z_][A-Za-z0-9_]*)?");

  private PostgreSQLFullText() {}

  public static TsVectorExpression toTsVector(Expression<String> document) {
    return tsVector(FullTextOps.TO_TSVECTOR, document);
  }

  public static TsVectorExpression toTsVector(String config, Expression<String> document) {
    return tsVector(FullTextOps.TO_TSVECTOR_WITH_CONFIG, regconfig(config), document);
  }

  public static TsQueryExpression toTsQuery(String query) {
    return tsQuery(FullTextOps.TO_TSQUERY, new BoundText(query));
  }

  public static TsQueryExpression toTsQuery(String config, String query) {
    return tsQuery(FullTextOps.TO_TSQUERY_WITH_CONFIG, regconfig(config), new BoundText(query));
  }

  public static TsQueryExpression plainToTsQuery(String query) {
    return tsQuery(FullTextOps.PLAINTO_TSQUERY, new BoundText(query));
  }

  public static TsQueryExpression plainToTsQuery(String config, String query) {
    return tsQuery(
        FullTextOps.PLAINTO_TSQUERY_WITH_CONFIG, regconfig(config), new BoundText(query));
  }

  public static TsQueryExpression phraseToTsQuery(String query) {
    return tsQuery(FullTextOps.PHRASETO_TSQUERY, new BoundText(query));
  }

  public static TsQueryExpression phraseToTsQuery(String config, String query) {
    return tsQuery(
        FullTextOps.PHRASETO_TSQUERY_WITH_CONFIG, regconfig(config), new BoundText(query));
  }

  /** Parses search engine style input, which never raises a syntax error */
  public static TsQueryExpression websearchToTsQuery(String query) {
    return tsQuery(FullTextOps.WEBSEARCH_TO_TSQUERY, new BoundText(query));
  }

  public static TsQueryExpression websearchToTsQuery(String config, String query) {
    return tsQuery(
        FullTextOps.WEBSEARCH_TO_TSQUERY_WITH_CONFIG, regconfig(config), new BoundText(query));
  }

  public static StringExpression tsHeadline(Expression<String> document, TsQueryExpression query) {
    return Expressions.stringOperation(FullTextOps.TS_HEADLINE, document, query);
  }

  public static StringExpression tsHeadline(
      String config, Expression<String> document, TsQueryExpression query) {
    return Expressions.stringOperation(
        FullTextOps.TS_HEADLINE_WITH_CONFIG, regconfig(config), document, query);
  }

  /**
   * @param options {@code ts_headline} options, for example {@code StartSel=<b>, StopSel=</b>}
   */
  public static StringExpression tsHeadline(
      String config, Expression<String> document, TsQueryExpression query, String options) {
    return Expressions.stringOperation(
        FullTextOps.TS_HEADLINE_WITH_CONFIG_AND_OPTIONS,
        regconfig(config),
        document,
        query,
        new BoundText(options));
  }

  private static Expression<Object> regconfig(String config) {
    if (config == null || !REGCONFIG_NAME.matcher(config).matches()) {
      throw new IllegalArgumentException("Invalid text search configuration name: " + config);
    }
    return Expressions.template(Object.class, "'" + config + "'::regconfig");
  }

  private static TsVectorExpression tsVector(FullTextOps op, Expression<?>... args) {
    return new TsVectorExpression(Expressions.simpleOperation(TsVector.class, op, args));
  }

  private static TsQueryExpression tsQuery(FullTextOps op, Expression<?>... args) {
    return new TsQueryExpression(Expressions.stringOperation(op, args));
  }
}
