---
layout: default
title: Full-Text Search
parent: Tutorials
nav_order: 11
---

# Querydsl Full-Text Search

The `querydsl-sql-fulltext` module adds type-safe full-text search to Querydsl
SQL. Each database has its own search syntax, so the module has a factory class
and a templates class for each database:

| Database | SQL templates | Factory | Functions |
|:---------|:--------------|:--------|:----------|
| PostgreSQL | `PostgreSQLFullTextTemplates` | `PostgreSQLFullText` | `to_tsvector`, `to_tsquery`, `plainto_tsquery`, `phraseto_tsquery`, `websearch_to_tsquery`, `@@`, `ts_rank`, `ts_rank_cd`, `ts_headline` |
| MySQL | `MySQLFullTextTemplates` | `MySQLFullText` | `MATCH ... AGAINST` in natural language mode, boolean mode or with query expansion |
| MariaDB | `MariaDBFullTextTemplates` | `MySQLFullText` | same as MySQL |
| SQL Server | `SQLServerFullTextTemplates` | `SQLServerFullText` | `CONTAINS`, `FREETEXT`, `CONTAINSTABLE`, `FREETEXTTABLE` |
| SQLite (FTS5) | `SQLiteFullTextTemplates` | `SQLiteFullText` | `MATCH`, `bm25`, `highlight`, `snippet` |

Oracle Text (`CONTAINS` with `SCORE`) is not supported.

If you use an expression with templates that do not support it, serialization
fails with `IllegalArgumentException: No pattern found for ...`. This happens
with the plain dialect templates too, such as `PostgreSQLTemplates`.

```xml
<dependency>
  <groupId>{{ site.group_id }}</groupId>
  <artifactId>querydsl-sql-fulltext</artifactId>
  <version>{{ site.querydsl_version }}</version>
</dependency>
```

```java
SQLQueryFactory queryFactory =
    new SQLQueryFactory(new Configuration(new PostgreSQLFullTextTemplates()), dataSource);
```

To combine full-text search with another extension, such as PostGIS, add the
operators from `FullTextSqlPatterns` to your own `SQLTemplates` subclass. For
PostgreSQL, also add the `TsVectorType` custom type.

## Search Text Is Always a Parameter

Every factory method takes the search text as a `String` and binds it as a
statement parameter. This holds even if you call `setUseLiterals(true)`, so
quotes and query operators in user input cannot change the SQL statement. Each
database still parses the text with its own query syntax. Some forms report a
syntax error for unbalanced input, such as `to_tsquery`, `CONTAINS` and FTS5
`MATCH`. To accept any input, use `websearchToTsQuery`, natural language mode,
or `FREETEXT`.

## PostgreSQL

Create the index in your schema. You can use a generated `tsvector` column or an
expression index:

```sql
create table article (
  id bigint primary key,
  title text,
  body text,
  search_vector tsvector generated always as
    (to_tsvector('english', coalesce(title, '') || ' ' || coalesce(body, ''))) stored);
create index on article using gin (search_vector);
create index on article using gin (to_tsvector('english', body));
```

The text search configuration (`regconfig`), such as `"english"`, is the first
argument of each function. It must be a name like `english` or
`public.my_config`, and it is written into the SQL as `'english'::regconfig`.
This lets PostgreSQL use an expression index. Use the overloads without a
configuration to fall back to `default_text_search_config`.

```java
TsQueryExpression query = PostgreSQLFullText.websearchToTsQuery("english", userInput);

List<Tuple> results = queryFactory
    .select(article.title, article.searchVector.rank(query))
    .from(article)
    .where(article.searchVector.matches(query))
    .orderBy(article.searchVector.rank(query).desc())
    .limit(10)
    .fetch();

List<Long> ids = queryFactory
    .select(article.id)
    .from(article)
    .where(PostgreSQLFullText.toTsVector("english", article.body)
        .matches(PostgreSQLFullText.plainToTsQuery("english", userInput)))
    .fetch();

StringExpression headline = PostgreSQLFullText.tsHeadline(
    "english", article.body, query, "StartSel=<b>, StopSel=</b>");
```

| Method | SQL |
|:-------|:----|
| `toTsVector(config, text)` | `to_tsvector(config, text)` |
| `toTsQuery(config, query)` | `to_tsquery(config, ?)` |
| `plainToTsQuery(config, query)` | `plainto_tsquery(config, ?)` |
| `phraseToTsQuery(config, query)` | `phraseto_tsquery(config, ?)` |
| `websearchToTsQuery(config, query)` | `websearch_to_tsquery(config, ?)` |
| `vector.matches(query)` | `vector @@ query` |
| `vector.rank(query)`, `vector.rank(query, normalization)` | `ts_rank` |
| `vector.rankCd(query)`, `vector.rankCd(query, normalization)` | `ts_rank_cd` |
| `tsHeadline(config, text, query, options)` | `ts_headline` |

## MySQL and MariaDB

The columns you pass to `match` must be the columns of a `FULLTEXT` index:

```sql
create table article (
  id bigint primary key,
  title varchar(200),
  body text,
  fulltext index (title, body));
```

A search is a predicate. Its `relevance()` is the same search used as a score:

```java
MatchAgainstExpression search =
    MySQLFullText.match(article.title, article.body).inBooleanMode("+search -engine*");

List<String> titles = queryFactory
    .select(article.title)
    .from(article)
    .where(search)
    .orderBy(search.relevance().desc())
    .fetch();
```

The modes are `inNaturalLanguageMode`, `inBooleanMode` and `withQueryExpansion`.

## SQL Server

SQL Server needs the Full-Text Search feature. The official Linux container
images do not include it, so install the `mssql-server-fts` package. Create a
full-text catalog and index on a table with a unique key index:

```sql
create fulltext catalog article_catalog;
create fulltext index on article (title, body)
  key index pk_article on article_catalog with change_tracking auto;
```

```java
List<Long> ids = queryFactory
    .select(article.id)
    .from(article)
    .where(SQLServerFullText.contains(article.body, "FORMSOF(INFLECTIONAL, rank)"))
    .fetch();

queryFactory.select(article.id)
    .from(article)
    .where(SQLServerFullText.freetext(List.of(article.title, article.body), userInput))
    .fetch();
```

`containsTable` and `freetextTable` return a `FullTextTable`. Join it on its
`KEY` column and sort by its `RANK` column:

```java
FullTextTable matches = SQLServerFullText.containsTable(
    article, List.of(article.title, article.body), "search OR documents", "ft");

List<Tuple> ranked = queryFactory
    .select(article.title, matches.rank())
    .from(article)
    .innerJoin(matches.function(), matches.alias())
    .on(matches.key(Long.class).eq(article.id))
    .orderBy(matches.rank().desc())
    .fetch();
```

## SQLite FTS5

Map the FTS5 virtual table like any other table. Search the whole table or a
single column:

```sql
create virtual table article using fts5(id unindexed, title, body);
```

```java
List<Tuple> results = queryFactory
    .select(article.title, SQLiteFullText.highlight(article, 2, "<b>", "</b>"))
    .from(article)
    .where(SQLiteFullText.match(article, "pasta OR noodle*"))
    .orderBy(SQLiteFullText.bm25(article).asc())
    .fetch();
```

A lower `bm25` score is a better match. The column index of `highlight` and
`snippet` is the position of the column in the `create virtual table` statement,
starting at zero.

## Code Generation

If you add `querydsl-sql-fulltext` to the `querydsl-maven-plugin` classpath,
PostgreSQL `tsvector` columns are generated as `TsVectorPath`. Their values are
read as `TsVector`, which holds the text form of the vector.

```xml
<plugin>
  <groupId>{{ site.group_id }}</groupId>
  <artifactId>querydsl-maven-plugin</artifactId>
  <version>{{ site.querydsl_version }}</version>
  ...
  <dependencies>
    <dependency>
      <groupId>{{ site.group_id }}</groupId>
      <artifactId>querydsl-sql-fulltext</artifactId>
      <version>{{ site.querydsl_version }}</version>
    </dependency>
  </dependencies>
</plugin>
```
