---
layout: default
title: Querying Lucene
parent: Tutorials
nav_order: 11
---

# Querying Lucene

The `querydsl-lucene` module builds [Apache Lucene](https://lucene.apache.org) 10 queries
from Querydsl predicates, and writes documents through an `IndexWriter`. Lucene 10 requires
Java 21, so this module is compiled for Java 21 while the rest of Querydsl targets Java 17.

## Maven Integration

```xml
<dependency>
  <groupId>{{ site.group_id }}</groupId>
  <artifactId>querydsl-lucene</artifactId>
  <version>{{ site.querydsl_version }}</version>
</dependency>
```

`lucene-core` comes in transitively. Add `lucene-analysis-common` or other analyzer modules
as your index needs them.

Lucene has no mapping annotations, so annotate the classes that describe your documents with
`@QueryEntity` (and nested types with `@QueryEmbeddable`) and generate the query types with the
general annotation processor:

```xml
<plugin>
  <groupId>org.apache.maven.plugins</groupId>
  <artifactId>maven-compiler-plugin</artifactId>
  <version>3.15.0</version>
  <configuration>
    <proc>full</proc>
    <generatedSourcesDirectory>${project.build.directory}/generated-sources/java</generatedSourcesDirectory>
    <annotationProcessorPaths>
      <path>
        <groupId>{{ site.group_id }}</groupId>
        <artifactId>querydsl-apt</artifactId>
        <version>{{ site.querydsl_version }}</version>
        <classifier>general</classifier>
      </path>
    </annotationProcessorPaths>
  </configuration>
</plugin>
```

```java
@QueryEntity
public class Book {
  private String isbn;
  private String title;
  private String author;
  private Integer year;
  private Address publisher; // @QueryEmbeddable, stored as "publisher.city", ...
  // getters and setters
}
```

Property names become field names; a nested property `publisher.city` maps to the field
`publisher.city`. Generating query types from an existing index is not supported: an index has
no schema that records the Java type of a field.

## Querying

```java
QBook book = QBook.book;
IndexSearcher searcher = new IndexSearcher(DirectoryReader.open(directory));

List<Document> documents = new LuceneQuery(searcher)
    .where(book.author.eq("Michael Crichton"), book.year.between(1980, 2000))
    .orderBy(book.year.desc())
    .limit(10)
    .fetch();
```

`LuceneQuery` returns Lucene `Document`s. `TypedQuery` maps each document with a
`Function<Document, T>`, or reads stored fields into a projection:

```java
List<Book> books = new TypedQuery<>(searcher, Projections.bean(Book.class, book.title, book.year))
    .where(book.title.startsWith("jurassic"))
    .fetch();
```

Results are ordered by relevance unless `orderBy` or `sort(Sort)` is given;
`sort(Sort.INDEXORDER)` restores the index order used by the old `querydsl-lucene5` module.
`fetch`, `fetchFirst`, `fetchOne`, `fetchCount`, `fetchResults`, `iterate` and `stream` are
available, as are `limit`, `offset`, parameters, `load(...)` to read only some stored fields and
`filter(Query)` to add non-scoring Lucene clauses.

Lucene collects the top `offset + limit` hits in memory before the first result is returned.
Without a `limit`, `fetch`, `iterate` and `stream` collect up to one entry per document in the
index, so set a `limit` on large indexes and page with `offset`.

### Operators

| Querydsl | Lucene |
|:---------|:-------|
| `and`, `or`, `not`, `ne`, `notIn` | `BooleanQuery` (`MUST`, `SHOULD`, `MUST_NOT`) |
| `eq` on strings | `TermQuery`, or `PhraseQuery` when the value has several words |
| `eq`, `in`, `lt`, `gt`, `loe`, `goe`, `between` on numbers | `IntPoint`, `LongPoint`, `FloatPoint`, `DoublePoint` queries |
| `lt`, `gt`, `loe`, `goe`, `between` on strings | `TermRangeQuery` |
| `in` on strings | `BooleanQuery` of `SHOULD` term or phrase clauses |
| `startsWith` | `PrefixQuery` |
| `like`, `endsWith`, `contains` | `WildcardQuery`; `like` accepts `*`/`?` and `%`/`_` |
| `LuceneExpressions.fuzzyLike` | `FuzzyQuery` |
| `LuceneExpressions.query(Query)` | any Lucene query, as is |

`Short` and `Byte` paths use `IntPoint`. Other operators (case-insensitive variants,
`isNull`, `length()`, arithmetic, comparisons between two paths, ...) throw an
`UnsupportedOperationException` when the query is built. Joins, grouping, aggregation and
subqueries are not part of the API.

String values are matched against indexed terms. `LuceneSerializer(lowerCase, splitTerms)`
controls how a value becomes terms: `lowerCase` matches fields indexed with a lower casing
analyzer and `splitTerms` splits on whitespace for tokenized fields. The default serializer
splits but does not lower case. `PhraseElement` and `TermElement` pass a value through
unchanged:

```java
new LuceneQuery(new LuceneSerializer(true, true), searcher)
    .where(book.isbn.eq(new TermElement("978-0-394-58816-2")));
```

Numeric fields must be indexed as points, as `IntField`, `LongField`, `FloatField` and
`DoubleField` do. Sorting uses doc values: `SortedNumericDocValues` for numbers (written by
those fields) and `SortedDocValues` for strings. Override `LuceneSerializer.toSortField` or
pass a `Sort` for other layouts.

## Writing

Insert, update and delete clauses work on an `IndexWriter`. They never commit: call
`writer.commit()` when the changes must be durable, and reopen readers (for example with
`SearcherManager.maybeRefresh()` or `DirectoryReader.openIfChanged`) before searching for them.

### Insert

```java
LuceneFieldMapper mapper = new DefaultFieldMapper(book.isbn);

new LuceneInsertClause(writer, LuceneSerializer.DEFAULT, mapper)
    .set(book.isbn, "978-0-394-58816-2")
    .set(book.title, "Jurassic Park")
    .set(book.year, 1990)
    .addBatch()
    .populate(book, otherBook)
    .execute();
```

`populate` copies every property that has a path in the query type, including embedded
types. `DefaultFieldMapper` stores every value and indexes:

- numbers as `IntField`, `LongField`, `FloatField` or `DoubleField`;
- the string paths passed to its constructor, and values of any other type (`toString()`),
  as untokenized `StringField`s with sort doc values;
- other strings as tokenized `TextField`s.

Implement `LuceneFieldMapper` for other choices, or `add(IndexableField)` a field directly.
Null values are skipped and collection values become several fields with the same name.

### Update

Lucene cannot change a document in place; `IndexWriter.updateDocument` deletes the documents
that contain a term and adds a new one. `LuceneUpdateClause` therefore takes a key, an
untokenized string field, and the whole replacement document:

```java
new LuceneUpdateClause(writer, book.isbn, "978-0-394-58816-2")
    .set(book.title, "Jurassic Park")
    .set(book.year, 1991)
    .execute();
```

Fields that are not set again are gone after the update. The key is written as a `StringField`,
so it has to be indexed the same way on insert, for example with
`new DefaultFieldMapper(book.isbn)`.

### Delete

```java
long deleted = new LuceneDeleteClause(writer)
    .where(book.year.lt(1950))
    .countAffected()
    .execute();
```

Without `where` every document is deleted.

### Affected counts

Lucene does not report how many documents a delete or update removed, so `execute()` returns
`-1` (unknown) by default. Call `countAffected()` to count them on a near real-time reader just
before the write: for an update, `0` then means the key was not found and the document was added.
Opening that reader flushes pending changes into a new small segment on every call, and the count
can be off while other threads write to the index, so leave it off for bulk or concurrent writes.
The insert clause always returns the number of documents added.
