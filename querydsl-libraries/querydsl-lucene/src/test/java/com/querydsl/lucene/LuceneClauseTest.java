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

import com.querydsl.core.QueryException;
import com.querydsl.core.types.Path;
import com.querydsl.core.types.dsl.Expressions;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.IntStream;
import org.apache.lucene.analysis.standard.StandardAnalyzer;
import org.apache.lucene.document.StoredField;
import org.apache.lucene.index.DirectoryReader;
import org.apache.lucene.index.IndexWriter;
import org.apache.lucene.index.IndexWriterConfig;
import org.apache.lucene.search.IndexSearcher;
import org.apache.lucene.store.ByteBuffersDirectory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class LuceneClauseTest {

  private final QPerson person = QPerson.person;

  private final LuceneSerializer serializer = new LuceneSerializer(true, true, person.id);

  private ByteBuffersDirectory directory;

  private IndexWriter writer;

  @BeforeEach
  void setUp() throws Exception {
    directory = new ByteBuffersDirectory();
    writer = new IndexWriter(directory, new IndexWriterConfig(new StandardAnalyzer()));
    var alice = new Person("1", "Alice Liddell", LocalDate.of(1852, 5, 4), 120L, List.of("a", "b"));
    alice.setAddress(new Address("Oxford"));
    newInsertClause()
        .populate(person, alice)
        .addBatch()
        .set(person.id, "2")
        .set(person.name, "Bob Builder")
        .set(person.followers, 5L)
        .execute();
    writer.commit();
  }

  @AfterEach
  void tearDown() throws Exception {
    writer.close();
  }

  private LuceneInsertClause newInsertClause() {
    return new LuceneInsertClause(writer, serializer);
  }

  private LuceneUpdateClause newUpdateClause(String keyValue) {
    return new LuceneUpdateClause(writer, serializer, person.id, keyValue);
  }

  private TypedQuery<Person> newPersonQuery(IndexSearcher searcher) {
    return new TypedQuery<>(
        serializer,
        searcher,
        doc -> {
          var loadedPerson = new Person();
          loadedPerson.setId(doc.get("id"));
          loadedPerson.setName(doc.get("name"));
          var followers = doc.getField("followers");
          loadedPerson.setFollowers(
              followers != null ? followers.numericValue().longValue() : null);
          var city = doc.get("address.city");
          loadedPerson.setAddress(city != null ? new Address(city) : null);
          return loadedPerson;
        });
  }

  private IndexSearcher openSearcher() throws Exception {
    return new IndexSearcher(DirectoryReader.open(writer));
  }

  @Test
  void insert_from_bean_and_paths() throws Exception {
    var searcher = openSearcher();
    assertThat(newPersonQuery(searcher).fetchCount()).isEqualTo(2);
    var alice = newPersonQuery(searcher).where(person.name.eq("alice")).fetchOne();
    assertThat(alice.getId()).isEqualTo("1");
    assertThat(alice.getFollowers()).isEqualTo(120L);
    assertThat(alice.getAddress().getCity()).isEqualTo("Oxford");
    assertThat(newPersonQuery(searcher).where(person.tags.any().eq("b")).fetchCount()).isEqualTo(1);
    assertThat(
            newPersonQuery(searcher)
                .where(person.birthDate.eq(LocalDate.of(1852, 5, 4)))
                .fetchCount())
        .isEqualTo(1);
    assertThat(newPersonQuery(searcher).where(person.followers.gt(10L)).fetchCount()).isEqualTo(1);
    assertThat(newPersonQuery(searcher).orderBy(person.followers.asc()).fetchFirst().getId())
        .isEqualTo("2");
    assertThat(newPersonQuery(searcher).orderBy(person.id.desc()).fetchFirst().getId())
        .isEqualTo("2");
  }

  @Test
  void insert_is_not_visible_to_an_open_searcher() throws Exception {
    var searcher = new IndexSearcher(DirectoryReader.open(directory));
    assertThat(newInsertClause().set(person.id, "3").execute()).isEqualTo(1);
    assertThat(newPersonQuery(searcher).fetchCount()).isEqualTo(2);
    assertThat(newPersonQuery(openSearcher()).fetchCount()).isEqualTo(3);
  }

  @Test
  void insert_raw_field() throws Exception {
    newInsertClause().set(person.id, "3").addField(new StoredField("note", "raw")).execute();
    var doc = new LuceneQuery(serializer, openSearcher()).where(person.id.eq("3")).fetchOne();
    assertThat(doc.get("note")).isEqualTo("raw");
  }

  @Test
  void insert_null_values_are_skipped() throws Exception {
    newInsertClause().set(person.id, "3").set(person.name, null).execute();
    var doc = new LuceneQuery(serializer, openSearcher()).where(person.id.eq("3")).fetchOne();
    assertThat(doc.getFields()).hasSize(1);
  }

  @Test
  void insert_empty_clause() {
    var emptyInsertClause = newInsertClause();
    assertThat(emptyInsertClause.isEmpty()).isTrue();
    assertThat(emptyInsertClause.execute()).isZero();
  }

  @Test
  @SuppressWarnings({"unchecked", "rawtypes"})
  void insert_uses_the_path_type_for_the_field_kind() throws Exception {
    Path rawFollowers = person.followers;
    newInsertClause().set(person.id, "3").set(rawFollowers, 7).execute();
    assertThat(newPersonQuery(openSearcher()).where(person.followers.eq(7L)).fetchCount())
        .isEqualTo(1);
    assertThatThrownBy(() -> newInsertClause().set(rawFollowers, "many").execute())
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("java.lang.Long");
    assertThatThrownBy(() -> newInsertClause().set(rawFollowers, 1.5).execute())
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void insert_polymorphic_path_keeps_one_field_kind() throws Exception {
    var extra = Expressions.simplePath(Object.class, person, "extra");
    newInsertClause().set(person.id, "3").set(extra, 1099511627776L).execute();
    newInsertClause().set(person.id, "4").set(extra, 5).execute();
    newInsertClause().set(person.id, "5").set(extra, "x").execute();
    writer.commit();
    assertThat(writer.isOpen()).isTrue();
    assertThat(newPersonQuery(openSearcher()).where(extra.eq(5)).fetchFirst().getId())
        .isEqualTo("4");
  }

  @Test
  void update_replaces_whole_document() throws Exception {
    var affectedCount = newUpdateClause("1").set(person.name, "Alice Hargreaves").execute();
    assertThat(affectedCount).isEqualTo(-1);
    var searcher = openSearcher();
    assertThat(newPersonQuery(searcher).fetchCount()).isEqualTo(2);
    var alice = newPersonQuery(searcher).where(person.id.eq("1")).fetchOne();
    assertThat(alice.getName()).isEqualTo("Alice Hargreaves");
    assertThat(alice.getFollowers()).isNull();
    assertThat(newPersonQuery(searcher).where(person.name.eq("liddell")).fetchCount()).isZero();
  }

  @Test
  void update_from_bean() throws Exception {
    var bob = new Person("2", "Robert Builder", null, 6L, List.of());
    assertThat(newUpdateClause("2").populate(person, bob).enableAffectedCount().execute())
        .isEqualTo(1);
    var updated = newPersonQuery(openSearcher()).where(person.id.eq("2")).fetchOne();
    assertThat(updated.getName()).isEqualTo("Robert Builder");
    assertThat(updated.getFollowers()).isEqualTo(6L);
  }

  @Test
  void update_missing_key_adds_document() throws Exception {
    var affectedCount =
        newUpdateClause("3").set(person.name, "Carol").enableAffectedCount().execute();
    assertThat(affectedCount).isZero();
    assertThat(newPersonQuery(openSearcher()).where(person.id.eq("3")).fetchCount()).isEqualTo(1);
  }

  @Test
  void update_cannot_change_key_and_keeps_the_document() throws Exception {
    var update = newUpdateClause("1").set(person.name, "Alice Hargreaves").set(person.id, "9");
    assertThatThrownBy(update::execute)
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("cannot be changed");
    update.set(person.id, "1").execute();
    var alice = newPersonQuery(openSearcher()).where(person.id.eq("1")).fetchOne();
    assertThat(alice.getName()).isEqualTo("Alice Hargreaves");
  }

  @Test
  void update_key_must_be_a_keyword_path() {
    assertThatThrownBy(
            () -> new LuceneUpdateClause(writer, LuceneSerializer.DEFAULT, person.id, "1"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("keyword");
  }

  @Test
  void delete_by_predicate() throws Exception {
    var deletedCount =
        new LuceneDeleteClause(writer, serializer).where(person.followers.lt(100L)).execute();
    assertThat(deletedCount).isEqualTo(-1);
    assertThat(newPersonQuery(openSearcher()).fetch())
        .extracting(Person::getId)
        .containsExactly("1");
  }

  @Test
  void delete_without_match() throws Exception {
    assertThat(
            new LuceneDeleteClause(writer).where(person.id.eq("9")).enableAffectedCount().execute())
        .isZero();
    assertThat(newPersonQuery(openSearcher()).fetchCount()).isEqualTo(2);
  }

  @Test
  void delete_with_empty_in_deletes_nothing() throws Exception {
    var deletedCount =
        new LuceneDeleteClause(writer, serializer)
            .where(person.id.in(List.of()), person.name.eq("alice"))
            .enableAffectedCount()
            .execute();
    assertThat(deletedCount).isZero();
    writer.commit();
    assertThat(newPersonQuery(openSearcher()).fetchCount()).isEqualTo(2);
  }

  @Test
  void delete_all() throws Exception {
    assertThat(new LuceneDeleteClause(writer).enableAffectedCount().execute()).isEqualTo(2);
    assertThat(newPersonQuery(openSearcher()).fetchCount()).isZero();
  }

  @Test
  void delete_rolls_back_without_commit() throws Exception {
    new LuceneDeleteClause(writer).execute();
    writer.rollback();
    try (var reader = DirectoryReader.open(directory)) {
      assertThat(newPersonQuery(new IndexSearcher(reader)).fetchCount()).isEqualTo(2);
    }
    writer = new IndexWriter(directory, new IndexWriterConfig());
  }

  @Test
  void delete_with_too_many_clauses_fails_in_the_caller_and_keeps_the_writer_open()
      throws Exception {
    var names = IntStream.range(0, 600).mapToObj(i -> "name" + i).toList();
    var tags = IntStream.range(0, 600).mapToObj(i -> "tag" + i).toList();
    var delete =
        new LuceneDeleteClause(writer, serializer)
            .where(person.name.in(names), person.tags.any().in(tags));
    assertThatThrownBy(delete::execute)
        .isInstanceOf(QueryException.class)
        .hasMessageContaining("clauses");
    writer.commit();
    assertThat(writer.getTragicException()).isNull();
    assertThat(writer.isOpen()).isTrue();
    assertThat(newPersonQuery(openSearcher()).fetchCount()).isEqualTo(2);
  }

  @Test
  void delete_unsupported_predicate() {
    assertThatThrownBy(() -> new LuceneDeleteClause(writer).where(person.name.isNull()).execute())
        .isInstanceOf(UnsupportedOperationException.class);
  }
}
