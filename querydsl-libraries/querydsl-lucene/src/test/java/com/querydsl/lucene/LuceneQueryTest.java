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

import com.querydsl.core.NonUniqueResultException;
import com.querydsl.core.QueryModifiers;
import com.querydsl.core.types.ParamNotSetException;
import com.querydsl.core.types.Projections;
import com.querydsl.core.types.dsl.Param;
import java.util.Set;
import org.apache.lucene.analysis.standard.StandardAnalyzer;
import org.apache.lucene.document.Document;
import org.apache.lucene.document.DoubleField;
import org.apache.lucene.document.Field.Store;
import org.apache.lucene.document.IntField;
import org.apache.lucene.document.SortedDocValuesField;
import org.apache.lucene.document.TextField;
import org.apache.lucene.index.DirectoryReader;
import org.apache.lucene.index.IndexWriter;
import org.apache.lucene.index.IndexWriterConfig;
import org.apache.lucene.index.Term;
import org.apache.lucene.search.IndexSearcher;
import org.apache.lucene.search.Sort;
import org.apache.lucene.search.SortField;
import org.apache.lucene.search.TermQuery;
import org.apache.lucene.store.ByteBuffersDirectory;
import org.apache.lucene.util.BytesRef;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class LuceneQueryTest {

  private final QBook book = QBook.book;

  private IndexSearcher searcher;

  private LuceneQuery query;

  private static Document createDocument(
      String title, String author, String text, int year, double gross) {
    var doc = new Document();
    doc.add(new TextField("title", title, Store.YES));
    doc.add(new SortedDocValuesField("title", new BytesRef(title)));
    doc.add(new TextField("author", author, Store.YES));
    doc.add(new TextField("text", text, Store.YES));
    doc.add(new IntField("year", year, Store.YES));
    doc.add(new DoubleField("gross", gross, Store.YES));
    return doc;
  }

  @BeforeEach
  void setUp() throws Exception {
    var directory = new ByteBuffersDirectory();
    try (var writer = new IndexWriter(directory, new IndexWriterConfig(new StandardAnalyzer()))) {
      writer.addDocument(
          createDocument(
              "Jurassic Park",
              "Michael Crichton",
              "It's a UNIX system! I know this!",
              1990,
              90.00));
      writer.addDocument(
          createDocument(
              "Nummisuutarit", "Aleksis Kivi", "ESKO. Ja iloitset ja riemuitset?", 1864, 10.00));
      writer.addDocument(
          createDocument(
              "The Lord of the Rings",
              "John R. R. Tolkien",
              "One Ring to rule them all, One Ring to find them",
              1954,
              89.00));
      writer.addDocument(
          createDocument(
              "Introduction to Algorithms",
              "Thomas H. Cormen, Charles E. Leiserson, Ronald L. Rivest, and Clifford Stein",
              "Bubble sort",
              1990,
              30.50));
    }
    searcher = new IndexSearcher(DirectoryReader.open(directory));
    query = new LuceneQuery(new LuceneSerializer(true, true), searcher);
  }

  @AfterEach
  void tearDown() throws Exception {
    searcher.getIndexReader().close();
  }

  @Test
  void between() {
    assertThat(query.where(book.year.between(1950, 1990)).fetchCount()).isEqualTo(3);
  }

  @Test
  void count_empty_where_clause() {
    assertThat(query.fetchCount()).isEqualTo(4);
  }

  @Test
  void count() {
    assertThat(query.where(book.title.eq("Jurassic Park")).fetchCount()).isEqualTo(1);
  }

  @Test
  void in() {
    assertThat(query.where(book.title.in("Jurassic Park", "Nummisuutarit")).fetchCount())
        .isEqualTo(2);
  }

  @Test
  void in_numeric() {
    assertThat(query.where(book.year.in(1990, 1864)).fetchCount()).isEqualTo(3);
  }

  @Test
  void in_toString() {
    assertThat(query.where(book.year.in(1990, 1864)).toString()).isEqualTo("year:{1864 1990}");
  }

  @Test
  void fetch_not_sorted_is_by_relevance() {
    var documents = query.where(book.text.eq("one ring")).fetch();
    assertThat(documents)
        .extracting(doc -> doc.get("title"))
        .containsExactly("The Lord of the Rings");
  }

  @Test
  void fetch_not_sorted_limit_and_offset() {
    query.where(book.year.between(1800, 2000));
    assertThat(query.limit(2).fetch()).hasSize(2);
    assertThat(query.limit(10).offset(2).fetch()).hasSize(2);
  }

  @Test
  void fetch_sorted_ascending_by_year() {
    var documents = query.where(book.year.between(1800, 2000)).orderBy(book.year.asc()).fetch();
    assertThat(documents)
        .extracting(doc -> doc.get("year"))
        .containsExactly("1864", "1954", "1990", "1990");
  }

  @Test
  void fetch_sorted_ascending_by_year_offset_2() {
    var documents = query.orderBy(book.year.asc()).offset(2).fetch();
    assertThat(documents).extracting(doc -> doc.get("year")).containsExactly("1990", "1990");
  }

  @Test
  void fetch_sorted_ascending_by_year_restrict_limit_2_offset_1() {
    var documents = query.orderBy(book.year.asc()).restrict(new QueryModifiers(2L, 1L)).fetch();
    assertThat(documents).extracting(doc -> doc.get("year")).containsExactly("1954", "1990");
  }

  @Test
  void fetch_lucene_sort() {
    var sort = new Sort(new SortField("title", SortField.Type.STRING, true));
    var documents = query.orderBy(book.year.asc()).orderBy(sort).fetch();
    assertThat(documents)
        .extracting(doc -> doc.get("title"))
        .containsExactly(
            "The Lord of the Rings",
            "Nummisuutarit",
            "Jurassic Park",
            "Introduction to Algorithms");
  }

  @Test
  void fetch_index_order() {
    assertThat(query.orderBy(Sort.INDEXORDER).limit(2).fetch())
        .extracting(doc -> doc.get("title"))
        .containsExactly("Jurassic Park", "Nummisuutarit");
  }

  @Test
  void fetch_sorted_descending_by_gross() {
    var documents =
        query.where(book.gross.between(0.0, 1000.00)).orderBy(book.gross.desc()).fetch();
    assertThat(documents)
        .extracting(doc -> doc.get("gross"))
        .containsExactly("90.0", "89.0", "30.5", "10.0");
  }

  @Test
  void fetch_sorted_descending_by_year_and_ascending_by_title() {
    var documents = query.orderBy(book.year.desc(), book.title.asc()).limit(2).fetch();
    assertThat(documents)
        .extracting(doc -> doc.get("title"))
        .containsExactly("Introduction to Algorithms", "Jurassic Park");
  }

  @Test
  void fetch_sorted_descending_by_year_and_descending_by_title() {
    var documents = query.orderBy(book.year.desc(), book.title.desc()).limit(2).fetch();
    assertThat(documents)
        .extracting(doc -> doc.get("title"))
        .containsExactly("Jurassic Park", "Introduction to Algorithms");
  }

  @Test
  void filter() {
    var documents = query.filter(new TermQuery(new Term("author", "kivi"))).fetch();
    assertThat(documents).extracting(doc -> doc.get("title")).containsExactly("Nummisuutarit");
  }

  @Test
  void offset_beyond_results() {
    assertThat(query.where(book.title.eq("Jurassic Park")).offset(30).fetch()).isEmpty();
  }

  @Test
  void loadOnlyFields_paths() {
    var document = query.where(book.title.ne("")).loadOnlyFields(book.title).fetchFirst();
    assertThat(document.get("title")).isNotNull();
    assertThat(document.get("year")).isNull();
  }

  @Test
  void loadOnlyFields_field_names() {
    var document = query.loadOnlyFields(Set.of("title")).fetch().getFirst();
    assertThat(document.get("title")).isNotNull();
    assertThat(document.get("year")).isNull();
  }

  @Test
  void fetchFirst() {
    assertThat(query.fetchFirst().get("title")).isEqualTo("Jurassic Park");
    assertThat(query.offset(3).fetchFirst().get("title")).isEqualTo("Introduction to Algorithms");
    assertThat(query.offset(10).fetchFirst()).isNull();
  }

  @Test
  void fetchFirst_considers_limit_and_offset() {
    assertThat(query.limit(1).offset(2).fetchFirst().get("title"))
        .isEqualTo("The Lord of the Rings");
  }

  @Test
  void fetchOne() {
    assertThat(query.where(book.title.startsWith("Nummi")).fetchOne().get("title"))
        .isEqualTo("Nummisuutarit");
  }

  @Test
  void fetchOne_considers_limit_and_offset() {
    assertThat(query.limit(1).offset(2).fetchOne().get("title")).isEqualTo("The Lord of the Rings");
    assertThat(query.offset(3).limit(5).fetchOne().get("title"))
        .isEqualTo("Introduction to Algorithms");
  }

  @Test
  void fetchOne_finds_more_than_one_result() {
    assertThatThrownBy(() -> query.where(book.year.eq(1990)).fetchOne())
        .isInstanceOf(NonUniqueResultException.class);
  }

  @Test
  void fetchOne_finds_no_results() {
    assertThat(query.where(book.year.eq(2200)).fetchOne()).isNull();
  }

  @Test
  void fetchOne_with_param() {
    var param = new Param<>(String.class, "title");
    var document = query.set(param, "Nummi").where(book.title.startsWith(param)).fetchOne();
    assertThat(document.get("title")).isEqualTo("Nummisuutarit");
  }

  @Test
  void fetchOne_param_not_set() {
    var param = new Param<>(String.class, "title");
    assertThatThrownBy(() -> query.where(book.title.startsWith(param)).fetchOne())
        .isInstanceOf(ParamNotSetException.class);
  }

  @Test
  void fetchResults() {
    var results =
        query
            .where(book.year.between(1800, 2000))
            .restrict(new QueryModifiers(2L, 1L))
            .orderBy(book.year.asc())
            .fetchResults();
    assertThat(results.getResults())
        .extracting(doc -> doc.get("year"))
        .containsExactly("1954", "1990");
    assertThat(results.getLimit()).isEqualTo(2);
    assertThat(results.getOffset()).isEqualTo(1);
    assertThat(results.getTotal()).isEqualTo(4);
  }

  @Test
  void limit_zero_returns_no_results() {
    query.limit(0);
    assertThat(query.fetch()).isEmpty();
    assertThat(query.fetchFirst()).isNull();
    assertThat(query.fetchOne()).isNull();
    assertThat(query.fetchCount()).isEqualTo(4);
    assertThat(query.limit(3).fetch()).hasSize(3);
  }

  @Test
  void negative_limit_and_offset_are_rejected() {
    assertThatThrownBy(() -> query.limit(-1)).isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> query.offset(-1)).isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void limit_and_offset_max_value() {
    assertThat(query.limit(Long.MAX_VALUE).fetch()).hasSize(4);
    assertThat(query.limit(Long.MAX_VALUE).offset(Integer.MAX_VALUE).fetch()).isEmpty();
  }

  @Test
  void iterate() {
    try (var iterator = query.where(book.year.between(1800, 2000)).iterate()) {
      var count = 0;
      while (iterator.hasNext()) {
        iterator.next();
        count++;
      }
      assertThat(count).isEqualTo(4);
    }
  }

  @Test
  void stream() {
    try (var documents = query.orderBy(book.year.asc()).stream()) {
      assertThat(documents.map(doc -> doc.get("title")).findFirst()).contains("Nummisuutarit");
    }
  }

  @Test
  void empty_index_returns_empty_list() throws Exception {
    var directory = new ByteBuffersDirectory();
    new IndexWriter(directory, new IndexWriterConfig()).close();
    try (var reader = DirectoryReader.open(directory)) {
      var emptyIndexQuery = new LuceneQuery(new IndexSearcher(reader));
      assertThat(emptyIndexQuery.fetch()).isEmpty();
      assertThat(emptyIndexQuery.fetchFirst()).isNull();
      assertThat(emptyIndexQuery.fetchCount()).isZero();
    }
  }

  @Test
  void bean_projection() {
    var books =
        new TypedQuery<>(
                new LuceneSerializer(true, true),
                searcher,
                Projections.bean(Book.class, book.title, book.year, book.gross))
            .where(book.author.eq("tolkien"))
            .fetch();
    assertThat(books).hasSize(1);
    assertThat(books.getFirst().getTitle()).isEqualTo("The Lord of the Rings");
    assertThat(books.getFirst().getYear()).isEqualTo(1954);
    assertThat(books.getFirst().getGross()).isEqualTo(89.0);
    assertThat(books.getFirst().getAuthor()).isNull();
  }

  @Test
  void function_projection() {
    var titleQuery =
        new TypedQuery<>(searcher, doc -> doc.get("title")).orderBy(book.year.asc()).limit(1);
    assertThat(titleQuery.fetch()).containsExactly("Nummisuutarit");
  }

  @Test
  void projection_of_expression_is_unsupported() {
    assertThatThrownBy(
            () -> new TypedQuery<>(searcher, Projections.tuple(book.title, book.year.add(1))))
        .isInstanceOf(UnsupportedOperationException.class);
  }
}
