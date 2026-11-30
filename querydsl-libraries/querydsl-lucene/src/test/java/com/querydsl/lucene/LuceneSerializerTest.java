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
package com.querydsl.lucene;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.querydsl.core.BooleanBuilder;
import com.querydsl.core.DefaultQueryMetadata;
import com.querydsl.core.QueryMetadata;
import com.querydsl.core.types.Expression;
import com.querydsl.core.types.Predicate;
import com.querydsl.core.types.dsl.CollectionPath;
import com.querydsl.core.types.dsl.DatePath;
import com.querydsl.core.types.dsl.Expressions;
import com.querydsl.core.types.dsl.NumberPath;
import com.querydsl.core.types.dsl.Param;
import com.querydsl.core.types.dsl.PathBuilder;
import com.querydsl.core.types.dsl.StringPath;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import org.apache.lucene.analysis.standard.StandardAnalyzer;
import org.apache.lucene.document.Document;
import org.apache.lucene.document.DoubleField;
import org.apache.lucene.document.Field.Store;
import org.apache.lucene.document.FloatField;
import org.apache.lucene.document.IntField;
import org.apache.lucene.document.LongField;
import org.apache.lucene.document.StringField;
import org.apache.lucene.document.TextField;
import org.apache.lucene.index.DirectoryReader;
import org.apache.lucene.index.IndexWriter;
import org.apache.lucene.index.IndexWriterConfig;
import org.apache.lucene.search.BooleanQuery;
import org.apache.lucene.search.IndexSearcher;
import org.apache.lucene.search.Sort;
import org.apache.lucene.search.SortField;
import org.apache.lucene.search.SortedNumericSortField;
import org.apache.lucene.store.ByteBuffersDirectory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class LuceneSerializerTest {

  private final PathBuilder<Object> entityPath = new PathBuilder<>(Object.class, "obj");
  private final StringPath title = entityPath.getString("title");
  private final StringPath author = entityPath.getString("author");
  private final StringPath text = entityPath.getString("text");
  private final StringPath rating = entityPath.getString("rating");
  private final StringPath code = entityPath.getString("code");
  private final DatePath<LocalDate> day = entityPath.getDate("day", LocalDate.class);
  private final NumberPath<Integer> year = entityPath.getNumber("year", Integer.class);
  private final NumberPath<Double> gross = entityPath.getNumber("gross", Double.class);
  private final NumberPath<Long> longField = entityPath.getNumber("longField", Long.class);
  private final NumberPath<Short> shortField = entityPath.getNumber("shortField", Short.class);
  private final NumberPath<Byte> byteField = entityPath.getNumber("byteField", Byte.class);
  private final NumberPath<Float> floatField = entityPath.getNumber("floatField", Float.class);
  private final CollectionPath<String, StringPath> titles =
      entityPath.getCollection("title", String.class, StringPath.class);

  private final LuceneSerializer serializer = new LuceneSerializer(true, true, code);
  private final QueryMetadata metadata = new DefaultQueryMetadata();

  private IndexSearcher searcher;

  @BeforeEach
  void setUp() throws Exception {
    var directory = new ByteBuffersDirectory();
    try (var writer = new IndexWriter(directory, new IndexWriterConfig(new StandardAnalyzer()))) {
      var doc = new Document();
      doc.add(new TextField("title", "Jurassic Park", Store.NO));
      doc.add(new TextField("author", "Michael Crichton", Store.NO));
      doc.add(new TextField("text", "It's a UNIX system! I know this!", Store.NO));
      doc.add(new TextField("rating", "Good", Store.NO));
      doc.add(new TextField("publisher", "", Store.NO));
      doc.add(new StringField("code", "JP 1990", Store.NO));
      doc.add(new StringField("day", "1993-06-11", Store.NO));
      doc.add(new IntField("year", 1990, Store.YES));
      doc.add(new DoubleField("gross", 900.0, Store.YES));
      doc.add(new LongField("longField", 1, Store.YES));
      doc.add(new IntField("shortField", 1, Store.YES));
      doc.add(new IntField("byteField", 1, Store.YES));
      doc.add(new FloatField("floatField", 1, Store.YES));
      writer.addDocument(doc);
    }
    searcher = new IndexSearcher(DirectoryReader.open(directory));
  }

  @AfterEach
  void tearDown() throws Exception {
    searcher.getIndexReader().close();
  }

  private void assertQueryHits(Expression<?> expression, int expectedHits) throws Exception {
    var query = serializer.toQuery(expression, metadata);
    assertThat(searcher.count(query)).isEqualTo(expectedHits);
  }

  private void assertQueryHits(Expression<?> expression, String expectedQuery, int expectedHits)
      throws Exception {
    var query = serializer.toQuery(expression, metadata);
    assertThat(query.toString()).isEqualTo(expectedQuery);
    assertThat(searcher.count(query)).isEqualTo(expectedHits);
  }

  private void assertUnsupported(Predicate predicate) {
    assertThatThrownBy(() -> serializer.toQuery(predicate, metadata))
        .as(predicate.toString())
        .isInstanceOf(UnsupportedOperationException.class);
  }

  @Test
  void nativeQueryElement() throws Exception {
    var authorQuery = serializer.toQuery(author.like("Michael"), metadata);
    var textQuery = serializer.toQuery(text.like("Text"), metadata);
    Predicate anyOfQueries =
        Expressions.anyOf(new NativeQueryElement(authorQuery), new NativeQueryElement(textQuery));
    assertQueryHits(anyOfQueries, "author:michael text:text", 1);
  }

  @Test
  void like() throws Exception {
    assertQueryHits(author.like("*ichael*"), "author:*ichael*", 1);
  }

  @Test
  void like_sql_wildcards() throws Exception {
    assertQueryHits(author.like("%ich_el"), "author:*ich?el", 1);
  }

  @Test
  void like_custom_wildcard_single_character() throws Exception {
    assertQueryHits(author.like("Mi?hael"), "author:mi?hael", 1);
  }

  @Test
  void like_custom_wildcard_multiple_character() throws Exception {
    assertQueryHits(text.like("*U*X*"), "text:*u*x*", 1);
  }

  @Test
  void like_phrase_is_unanchored_between_terms() throws Exception {
    assertQueryHits(title.like("*rassic Par*"), "+title:*rassic* +title:*par*", 1);
  }

  @Test
  void like_or_like() throws Exception {
    assertQueryHits(
        title.like("House").or(author.like("*ichae*")), "title:house author:*ichae*", 1);
  }

  @Test
  void like_and_like() throws Exception {
    assertQueryHits(
        title.like("*assic*").and(rating.like("G?od")), "+title:*assic* +rating:g?od", 1);
  }

  @Test
  void eq() throws Exception {
    assertQueryHits(rating.eq("good"), "rating:good", 1);
  }

  @Test
  void eq_with_deep_path() throws Exception {
    var deepPath = entityPath.get("property1", Object.class).getString("property2");
    assertQueryHits(deepPath.eq("good"), "property1.property2:good", 0);
  }

  @Test
  void fuzzyLike() throws Exception {
    assertQueryHits(LuceneExpressions.fuzzyLike(rating, "Good"), "rating:Good~2", 1);
    assertQueryHits(LuceneExpressions.fuzzyLike(rating, "gold"), "rating:gold~2", 1);
  }

  @Test
  void fuzzyLike_with_similarity() throws Exception {
    assertQueryHits(LuceneExpressions.fuzzyLike(rating, "goad", 1), "rating:goad~1", 1);
    assertQueryHits(LuceneExpressions.fuzzyLike(rating, "gaad", 1), "rating:gaad~1", 0);
  }

  @Test
  void fuzzyLike_with_similarity_and_prefix() throws Exception {
    assertQueryHits(LuceneExpressions.fuzzyLike(rating, "goad", 2, 2), "rating:goad~2", 1);
    assertQueryHits(LuceneExpressions.fuzzyLike(rating, "food", 2, 1), "rating:food~2", 0);
  }

  @Test
  void eq_numeric_integer() throws Exception {
    assertQueryHits(year.eq(1990), "year:[1990 TO 1990]", 1);
    assertQueryHits(year.eq(1991), 0);
  }

  @Test
  void eq_numeric_double() throws Exception {
    assertQueryHits(gross.eq(900.00), "gross:[900.0 TO 900.0]", 1);
  }

  @Test
  void eq_numeric() throws Exception {
    assertQueryHits(longField.eq(1L), 1);
    assertQueryHits(shortField.eq((short) 1), 1);
    assertQueryHits(byteField.eq((byte) 1), 1);
    assertQueryHits(floatField.eq(1.0f), 1);
  }

  @Test
  void eq_unsupported_numeric_type() {
    var bigDecimalGross = entityPath.getNumber("gross", BigDecimal.class);
    assertThatThrownBy(() -> serializer.toQuery(bigDecimalGross.eq(BigDecimal.ONE), metadata))
        .isInstanceOf(UnsupportedOperationException.class)
        .hasMessageContaining("java.math.BigDecimal");
  }

  @Test
  void wider_parameter_is_narrowed_only_when_exact() throws Exception {
    var longParam = new Param<>(Long.class, "p");
    metadata.setParam(longParam, 1990L);
    assertQueryHits(year.goe(longParam), "year:[1990 TO 2147483647]", 1);
    metadata.setParam(longParam, 4294967295L);
    assertThatThrownBy(() -> serializer.toQuery(year.gt(longParam), metadata))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("4294967295");
  }

  @Test
  void non_integral_value_on_integer_path_is_rejected() throws Exception {
    var doubleParam = new Param<>(Double.class, "d");
    metadata.setParam(doubleParam, 1.5);
    assertThatThrownBy(() -> serializer.toQuery(year.goe(doubleParam), metadata))
        .isInstanceOf(IllegalArgumentException.class);
    metadata.setParam(doubleParam, 0.1);
    assertThatThrownBy(() -> serializer.toQuery(floatField.lt(doubleParam), metadata))
        .isInstanceOf(IllegalArgumentException.class);
    metadata.setParam(doubleParam, 0.5);
    assertQueryHits(floatField.gt(doubleParam), 1);
    assertQueryHits(longField.in(1L, Long.MAX_VALUE), 1);
  }

  @Test
  void equals_ignores_case() throws Exception {
    assertQueryHits(title.eq("Jurassic"), "title:jurassic", 1);
  }

  @Test
  void equals_ignore_case_is_unsupported() {
    assertThatThrownBy(() -> serializer.toQuery(title.equalsIgnoreCase("House"), metadata))
        .isInstanceOf(UnsupportedOperationException.class)
        .hasMessageContaining("EQ_IGNORE_CASE");
  }

  @Test
  void lower_is_accepted_only_when_lower_casing() throws Exception {
    assertQueryHits(title.lower().eq("Jurassic"), "title:jurassic", 1);
    assertThatThrownBy(() -> LuceneSerializer.DEFAULT.toQuery(title.lower().eq("x"), metadata))
        .isInstanceOf(UnsupportedOperationException.class)
        .hasMessageContaining("lowerCase");
  }

  @Test
  void eq_and_eq() throws Exception {
    assertQueryHits(
        title.eq("Jurassic Park").and(year.eq(1990)),
        "+title:\"jurassic park\" +year:[1990 TO 1990]",
        1);
  }

  @Test
  void eq_and_eq_and_eq_is_flattened() throws Exception {
    assertQueryHits(
        title.eq("Jurassic Park").and(year.eq(1990)).and(author.eq("Michael Crichton")),
        "+title:\"jurassic park\" +year:[1990 TO 1990] +author:\"michael crichton\"",
        1);
  }

  @Test
  void eq_or_eq_and_eq_does_not_find_results() throws Exception {
    assertQueryHits(
        title.eq("jeeves").or(rating.eq("superb")).and(author.eq("michael crichton")),
        "+(title:jeeves rating:superb) +author:\"michael crichton\"",
        0);
  }

  @Test
  void eq_phrase() throws Exception {
    assertQueryHits(title.eq("Jurassic Park"), "title:\"jurassic park\"", 1);
  }

  @Test
  void eq_phrase_element_is_not_lower_cased() throws Exception {
    assertQueryHits(title.eq(new PhraseElement("Jurassic Park")), "title:\"Jurassic Park\"", 0);
    assertQueryHits(title.eq(new PhraseElement("jurassic park")), "title:\"jurassic park\"", 1);
  }

  @Test
  void eq_term_element_is_not_split() throws Exception {
    assertQueryHits(title.eq(new TermElement("jurassic park")), "title:jurassic park", 0);
    assertQueryHits(title.eq(new TermElement("jurassic")), "title:jurassic", 1);
  }

  @Test
  void eq_phrase_matches_tokens_not_exact_value() throws Exception {
    assertQueryHits(text.eq("UNIX System"), "text:\"unix system\"", 1);
  }

  @Test
  void eq_phrase_does_not_find_results_because_word_in_middle() throws Exception {
    assertQueryHits(title.eq("Jurassic Amusement Park"), "title:\"jurassic amusement park\"", 0);
  }

  @Test
  void keyword_path_is_matched_as_one_unchanged_term() throws Exception {
    assertQueryHits(code.eq("JP 1990"), "code:JP 1990", 1);
    assertQueryHits(code.eq("jp 1990"), 0);
    assertQueryHits(code.in("JP 1990", "X Y"), "code:JP 1990 code:X Y", 1);
    assertQueryHits(code.ne("JP 1990"), "-code:JP 1990 +*:*", 0);
    assertQueryHits(code.notIn("A B", "C D"), 1);
    assertQueryHits(code.startsWith("JP "), "code:JP *", 1);
  }

  @Test
  void non_string_path_is_matched_as_one_term() throws Exception {
    assertQueryHits(day.eq(LocalDate.of(1993, 6, 11)), "day:1993-06-11", 1);
    assertQueryHits(day.in(LocalDate.of(1993, 6, 11), LocalDate.of(2000, 1, 1)), 1);
  }

  @Test
  void range_on_non_string_non_numeric_path_is_unsupported() {
    assertUnsupported(day.lt(LocalDate.of(2020, 1, 1)));
    assertUnsupported(day.between(LocalDate.of(1990, 1, 1), LocalDate.of(2000, 1, 1)));
    assertUnsupported(entityPath.getDate("published", Date.class).gt(new Date()));
    assertUnsupported(entityPath.getComparable("flag", Boolean.class).goe(true));
  }

  @Test
  void like_not_finds_non_matching_documents() throws Exception {
    assertQueryHits(title.like("*H*e*").not(), "-title:*h*e* +*:*", 1);
  }

  @Test
  void eq_not_does_not_find_results() throws Exception {
    assertQueryHits(title.eq("Jurassic Park").not(), "-title:\"jurassic park\" +*:*", 0);
  }

  @Test
  void eq_not_finds_one() throws Exception {
    assertQueryHits(title.eq("house").not(), "-title:house +*:*", 1);
  }

  @Test
  void eq_and_eq_not_does_not_find_results_because_second_expression_finds_nothing()
      throws Exception {
    assertQueryHits(
        rating.eq("superb").and(title.eq("house").not()), "+rating:superb +(-title:house +*:*)", 0);
  }

  @Test
  void not_equals_finds_one() throws Exception {
    assertQueryHits(title.ne("house"), "-title:house +*:*", 1);
  }

  @Test
  void not_equals_finds_none() throws Exception {
    assertQueryHits(title.ne("Jurassic Park"), "-title:\"jurassic park\" +*:*", 0);
  }

  @Test
  void not_equals_numeric() throws Exception {
    assertQueryHits(year.ne(1990), 0);
    assertQueryHits(year.ne(1991), 1);
  }

  @Test
  void nothing_found_with_not_equals_or_equals() throws Exception {
    assertQueryHits(
        title.ne("jurassic park").or(rating.eq("lousy")),
        "(-title:\"jurassic park\" +*:*) rating:lousy",
        0);
  }

  @Test
  void ne_and_eq() throws Exception {
    assertQueryHits(
        title.ne("house").and(rating.eq("good")), "+(-title:house +*:*) +rating:good", 1);
  }

  @Test
  void startsWith() throws Exception {
    assertQueryHits(title.startsWith("Jurassi"), "title:jurassi*", 1);
  }

  @Test
  void startsWith_phrase() throws Exception {
    assertQueryHits(title.startsWith("jurassic par"), "+title:jurassic* +title:*par*", 1);
  }

  @Test
  void startsWith_ignore_case_is_unsupported() {
    assertUnsupported(title.startsWithIgnoreCase("urassic"));
  }

  @Test
  void endsWith() throws Exception {
    assertQueryHits(title.endsWith("ark"), "title:*ark", 1);
  }

  @Test
  void endsWith_phrase() throws Exception {
    assertQueryHits(title.endsWith("sic Park"), "+title:*sic* +title:*park", 1);
    assertQueryHits(title.endsWith("sic Par"), "+title:*sic* +title:*par", 0);
  }

  @Test
  void contains() throws Exception {
    assertQueryHits(title.contains("rassi"), "title:*rassi*", 1);
  }

  @Test
  void contains_phrase() throws Exception {
    assertQueryHits(title.contains("rassi Pa"), "+title:*rassi* +title:*pa*", 1);
  }

  @Test
  void contains_user_inputted_wildcards_dont_work() throws Exception {
    assertQueryHits(title.contains("r*i"), "title:*r\\*i*", 0);
  }

  @Test
  void between() throws Exception {
    assertQueryHits(title.between("Indiana", "Kundun"), "title:[indiana TO kundun]", 1);
  }

  @Test
  void between_bounds_are_not_split() throws Exception {
    assertQueryHits(
        title.between("Indiana Jones", "Kundun Two"), "title:[indiana jones TO kundun two]", 1);
  }

  @Test
  void between_numeric_integer() throws Exception {
    assertQueryHits(year.between(1980, 2000), "year:[1980 TO 2000]", 1);
  }

  @Test
  void between_numeric_double() throws Exception {
    assertQueryHits(gross.between(10.00, 19030.00), "gross:[10.0 TO 19030.0]", 1);
  }

  @Test
  void between_numeric() throws Exception {
    assertQueryHits(longField.between(0L, 2L), "longField:[0 TO 2]", 1);
    assertQueryHits(shortField.between((short) 0, (short) 2), "shortField:[0 TO 2]", 1);
    assertQueryHits(byteField.between((byte) 0, (byte) 2), "byteField:[0 TO 2]", 1);
    assertQueryHits(floatField.between(0.0f, 2.0f), "floatField:[0.0 TO 2.0]", 1);
  }

  @Test
  void between_is_inclusive() throws Exception {
    assertQueryHits(title.between("Jurassic", "Kundun"), 1);
    assertQueryHits(title.between("Indiana", "Jurassic"), 1);
    assertQueryHits(title.between("Indiana", "Jurassib"), 0);
  }

  @Test
  void in() throws Exception {
    assertQueryHits(title.in(Arrays.asList("jurassic", "park")), "title:jurassic title:park", 1);
    assertQueryHits(title.in("jurassic", "park"), "title:jurassic title:park", 1);
    assertQueryHits(title.eq("jurassic").or(title.eq("park")), "title:jurassic title:park", 1);
  }

  @Test
  void in_numeric() throws Exception {
    assertQueryHits(year.in(1864, 1990), "year:{1864 1990}", 1);
    assertQueryHits(year.in(1864, 1991), 0);
    assertQueryHits(longField.in(1L, 2L), 1);
    assertQueryHits(floatField.in(1.0f), 1);
    assertQueryHits(gross.in(900.0), 1);
  }

  @Test
  void empty_in_matches_nothing_inside_and() throws Exception {
    assertQueryHits(title.in(List.of()), "MatchNoDocsQuery(\"\")", 0);
    assertQueryHits(title.eq("jurassic").and(title.in(List.of())), 0);
    assertQueryHits(year.eq(1990).and(year.in(List.of())), 0);
    assertQueryHits(title.notIn(List.of()), 1);
  }

  @Test
  void empty_native_query_matches_nothing_inside_and() throws Exception {
    var emptyQuery = LuceneExpressions.wrapQuery(new BooleanQuery.Builder().build());
    assertQueryHits(title.eq("jurassic").and(emptyQuery), 0);
  }

  @Test
  void not_in() throws Exception {
    assertQueryHits(year.notIn(1864, 1990), 0);
    assertQueryHits(title.notIn("house"), 1);
  }

  @Test
  void lt() throws Exception {
    assertQueryHits(rating.lt("Superb"), "rating:{* TO superb}", 1);
    assertQueryHits(rating.lt("Good"), "rating:{* TO good}", 0);
  }

  @Test
  void lt_numeric() throws Exception {
    assertQueryHits(year.lt(1991), "year:[-2147483648 TO 1990]", 1);
    assertQueryHits(year.lt(1990), 0);
    assertQueryHits(gross.lt(10000.0), 1);
    assertQueryHits(gross.lt(900.0), 0);
    assertQueryHits(longField.lt(Long.MIN_VALUE), "MatchNoDocsQuery(\"\")", 0);
  }

  @Test
  void loe() throws Exception {
    assertQueryHits(rating.loe("Superb"), "rating:[* TO superb]", 1);
    assertQueryHits(rating.loe("Good"), 1);
    assertQueryHits(rating.loe("Bad"), 0);
  }

  @Test
  void loe_numeric() throws Exception {
    assertQueryHits(year.loe(1990), "year:[-2147483648 TO 1990]", 1);
    assertQueryHits(year.loe(1989), 0);
    assertQueryHits(gross.loe(900.0), 1);
    assertQueryHits(gross.loe(899.9), 0);
  }

  @Test
  void gt() throws Exception {
    assertQueryHits(rating.gt("Bad"), "rating:{bad TO *}", 1);
    assertQueryHits(rating.gt("Good"), 0);
  }

  @Test
  void gt_numeric() throws Exception {
    assertQueryHits(year.gt(1989), "year:[1990 TO 2147483647]", 1);
    assertQueryHits(year.gt(1990), 0);
    assertQueryHits(gross.gt(100.00), 1);
    assertQueryHits(gross.gt(900.00), 0);
    assertQueryHits(floatField.gt(0.99f), 1);
    assertQueryHits(floatField.gt(1.0f), 0);
    assertQueryHits(year.gt(Integer.MAX_VALUE), "MatchNoDocsQuery(\"\")", 0);
  }

  @Test
  void goe() throws Exception {
    assertQueryHits(rating.goe("Bad"), "rating:[bad TO *]", 1);
    assertQueryHits(rating.goe("Good"), 1);
    assertQueryHits(rating.goe("Hood"), 0);
  }

  @Test
  void goe_numeric() throws Exception {
    assertQueryHits(year.goe(1990), "year:[1990 TO 2147483647]", 1);
    assertQueryHits(year.goe(1991), 0);
    assertQueryHits(gross.goe(900.00), 1);
    assertQueryHits(gross.goe(900.10), 0);
  }

  @Test
  void empty_strings() throws Exception {
    assertQueryHits(title.eq(""), "title:", 0);
    assertQueryHits(title.ne(""), "-title: +*:*", 1);
    assertQueryHits(title.contains(""), "title:**", 1);
    assertQueryHits(title.like(""), "title:", 0);
    assertQueryHits(title.startsWith(""), "title:*", 1);
    assertQueryHits(title.endsWith(""), "title:*", 1);
    assertQueryHits(title.between("", ""), "title:[ TO ]", 0);
  }

  @Test
  void whitespace_only_strings_are_trimmed() throws Exception {
    assertQueryHits(title.eq("   "), "title:", 0);
    assertQueryHits(title.startsWith(" \t "), "title:*", 1);
    assertQueryHits(title.in(" ", "park"), "title: title:park", 1);
    assertQueryHits(title.eq(new PhraseElement("  ")), "title:", 0);
    assertQueryHits(title.eq(" Jurassic  Park "), "title:\"jurassic park\"", 1);
  }

  @Test
  void booleanBuilder() throws Exception {
    assertQueryHits(new BooleanBuilder(gross.goe(900.10)), 0);
  }

  @Test
  void pathAny() throws Exception {
    assertQueryHits(titles.any().eq("Jurassic"), "title:jurassic", 1);
  }

  @Test
  void path_operand_is_unsupported() {
    assertThatThrownBy(() -> serializer.toQuery(title.eq(author), metadata))
        .isInstanceOf(UnsupportedOperationException.class)
        .hasMessageContaining("constants and parameters");
  }

  @Test
  void unsupported_operators_fail_early() {
    List<Predicate> unsupportedPredicates =
        List.of(
            title.length().eq(5),
            title.isNull(),
            title.isEmpty(),
            title.matches("J.*"),
            year.add(1).gt(1990),
            title.likeIgnoreCase("j%"),
            title.upper().eq("X"));
    for (Predicate predicate : unsupportedPredicates) {
      assertThatThrownBy(() -> LuceneSerializer.DEFAULT.toQuery(predicate, metadata))
          .as(predicate.toString())
          .isInstanceOf(UnsupportedOperationException.class);
    }
  }

  @Test
  void isKeyword() {
    assertThat(serializer.isKeyword(code)).isTrue();
    assertThat(serializer.isKeyword(day)).isTrue();
    assertThat(serializer.isKeyword(title)).isFalse();
    assertThat(serializer.isKeyword(titles.any())).isFalse();
    assertThat(serializer.isKeyword(year)).isFalse();
  }

  @Test
  void toSort() {
    var sort = serializer.toSort(List.of(year.desc(), title.asc(), gross.asc()));
    assertThat(sort)
        .isEqualTo(
            new Sort(
                new SortedNumericSortField("year", SortField.Type.INT, true),
                new SortField("title", SortField.Type.STRING),
                new SortedNumericSortField("gross", SortField.Type.DOUBLE)));
  }

  @Test
  void toSort_unsupported_number_falls_back_to_string() {
    var bigDecimalGross = entityPath.getNumber("gross", BigDecimal.class);
    assertThat(serializer.toSort(List.of(bigDecimalGross.asc())))
        .isEqualTo(new Sort(new SortField("gross", SortField.Type.STRING)));
  }

  @Test
  void toSort_null_handling_is_unsupported() {
    assertThatThrownBy(() -> serializer.toSort(List.of(title.asc().nullsFirst())))
        .isInstanceOf(UnsupportedOperationException.class);
  }
}
