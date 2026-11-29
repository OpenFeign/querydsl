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

import java.time.LocalDate;
import java.util.List;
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

  private final LuceneFieldMapper mapper = new DefaultFieldMapper(person.id);

  private final LuceneSerializer serializer = new LuceneSerializer(true, true);

  private ByteBuffersDirectory directory;

  private IndexWriter writer;

  @BeforeEach
  void setUp() throws Exception {
    directory = new ByteBuffersDirectory();
    writer = new IndexWriter(directory, new IndexWriterConfig(new StandardAnalyzer()));
    var alice = new Person("1", "Alice Liddell", LocalDate.of(1852, 5, 4), 120L, List.of("a", "b"));
    alice.setAddress(new Address("Oxford"));
    insert()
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

  private LuceneInsertClause insert() {
    return new LuceneInsertClause(writer, serializer, mapper);
  }

  private TypedQuery<Person> query(IndexSearcher searcher) {
    return new TypedQuery<>(
        serializer,
        searcher,
        doc -> {
          var result = new Person();
          result.setId(doc.get("id"));
          result.setName(doc.get("name"));
          var followers = doc.getField("followers");
          result.setFollowers(followers != null ? followers.numericValue().longValue() : null);
          var city = doc.get("address.city");
          result.setAddress(city != null ? new Address(city) : null);
          return result;
        });
  }

  private IndexSearcher searcher() throws Exception {
    return new IndexSearcher(DirectoryReader.open(writer));
  }

  @Test
  void insert_from_bean_and_paths() throws Exception {
    var searcher = searcher();
    assertThat(query(searcher).fetchCount()).isEqualTo(2);
    var alice = query(searcher).where(person.name.eq("alice")).fetchOne();
    assertThat(alice.getId()).isEqualTo("1");
    assertThat(alice.getFollowers()).isEqualTo(120L);
    assertThat(alice.getAddress().getCity()).isEqualTo("Oxford");
    assertThat(query(searcher).where(person.tags.any().eq("b")).fetchCount()).isEqualTo(1);
    assertThat(query(searcher).where(person.birthDate.eq(LocalDate.of(1852, 5, 4))).fetchCount())
        .isEqualTo(1);
    assertThat(query(searcher).where(person.followers.gt(10L)).fetchCount()).isEqualTo(1);
    assertThat(query(searcher).orderBy(person.followers.asc()).fetchFirst().getId()).isEqualTo("2");
    assertThat(query(searcher).orderBy(person.id.desc()).fetchFirst().getId()).isEqualTo("2");
  }

  @Test
  void insert_is_not_visible_to_an_open_searcher() throws Exception {
    var searcher = new IndexSearcher(DirectoryReader.open(directory));
    assertThat(insert().set(person.id, "3").execute()).isEqualTo(1);
    assertThat(query(searcher).fetchCount()).isEqualTo(2);
    assertThat(query(searcher()).fetchCount()).isEqualTo(3);
  }

  @Test
  void insert_raw_field() throws Exception {
    insert().set(person.id, "3").add(new StoredField("note", "raw")).execute();
    var doc = new LuceneQuery(serializer, searcher()).where(person.id.eq("3")).fetchOne();
    assertThat(doc.get("note")).isEqualTo("raw");
  }

  @Test
  void insert_null_values_are_skipped() throws Exception {
    insert().set(person.id, "3").set(person.name, null).execute();
    var doc = new LuceneQuery(serializer, searcher()).where(person.id.eq("3")).fetchOne();
    assertThat(doc.getFields()).hasSize(1);
  }

  @Test
  void insert_empty_clause() {
    var insert = insert();
    assertThat(insert.isEmpty()).isTrue();
    assertThat(insert.execute()).isZero();
  }

  @Test
  void update_replaces_whole_document() throws Exception {
    var replaced =
        new LuceneUpdateClause(writer, serializer, mapper, person.id, "1")
            .set(person.name, "Alice Hargreaves")
            .execute();
    assertThat(replaced).isEqualTo(-1);
    var searcher = searcher();
    assertThat(query(searcher).fetchCount()).isEqualTo(2);
    var alice = query(searcher).where(person.id.eq("1")).fetchOne();
    assertThat(alice.getName()).isEqualTo("Alice Hargreaves");
    assertThat(alice.getFollowers()).isNull();
    assertThat(query(searcher).where(person.name.eq("liddell")).fetchCount()).isZero();
  }

  @Test
  void update_from_bean() throws Exception {
    var bob = new Person("2", "Robert Builder", null, 6L, List.of());
    assertThat(
            new LuceneUpdateClause(writer, person.id, "2")
                .populate(person, bob)
                .countAffected()
                .execute())
        .isEqualTo(1);
    var updated = query(searcher()).where(person.id.eq("2")).fetchOne();
    assertThat(updated.getName()).isEqualTo("Robert Builder");
    assertThat(updated.getFollowers()).isEqualTo(6L);
  }

  @Test
  void update_missing_key_adds_document() throws Exception {
    var replaced =
        new LuceneUpdateClause(writer, person.id, "3")
            .set(person.name, "Carol")
            .countAffected()
            .execute();
    assertThat(replaced).isZero();
    assertThat(query(searcher()).where(person.id.eq("3")).fetchCount()).isEqualTo(1);
  }

  @Test
  void update_cannot_change_key() {
    var update = new LuceneUpdateClause(writer, person.id, "1").set(person.id, "9");
    assertThatThrownBy(update::execute)
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("cannot be changed");
  }

  @Test
  void delete_by_predicate() throws Exception {
    var deleted =
        new LuceneDeleteClause(writer, serializer).where(person.followers.lt(100L)).execute();
    assertThat(deleted).isEqualTo(-1);
    var searcher = searcher();
    assertThat(query(searcher).fetch()).extracting(Person::getId).containsExactly("1");
  }

  @Test
  void delete_without_match() throws Exception {
    assertThat(new LuceneDeleteClause(writer).where(person.id.eq("9")).countAffected().execute())
        .isZero();
    assertThat(query(searcher()).fetchCount()).isEqualTo(2);
  }

  @Test
  void delete_all() throws Exception {
    assertThat(new LuceneDeleteClause(writer).countAffected().execute()).isEqualTo(2);
    assertThat(query(searcher()).fetchCount()).isZero();
  }

  @Test
  void delete_rolls_back_without_commit() throws Exception {
    new LuceneDeleteClause(writer).execute();
    writer.rollback();
    try (var reader = DirectoryReader.open(directory)) {
      assertThat(query(new IndexSearcher(reader)).fetchCount()).isEqualTo(2);
    }
    writer = new IndexWriter(directory, new IndexWriterConfig());
  }

  @Test
  void delete_unsupported_predicate() {
    assertThatThrownBy(() -> new LuceneDeleteClause(writer).where(person.name.isNull()).execute())
        .isInstanceOf(UnsupportedOperationException.class);
  }
}
