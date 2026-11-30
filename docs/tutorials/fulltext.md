---
layout: default
title: Full-Text Search
parent: Tutorials
nav_order: 11
---

# fluentQ Full-Text Search

The `fluentq-sql-fulltext` module adds type-safe full-text search to fluentQ
SQL. Searches are methods of the query type paths, so code generation adds the
full-text paths of each table:

| Database | SQL templates | Paths | Functions |
|:---------|:--------------|:------|:----------|
| PostgreSQL | `PostgreSQLTemplates` | `TsVectorPath`, `ToTsVector` | `to_tsvector`, `to_tsquery`, `plainto_tsquery`, `phraseto_tsquery`, `websearch_to_tsquery`, `@@`, `ts_rank`, `ts_rank_cd`, `ts_headline` |
| MySQL | `MySQLTemplates` | `FullTextIndex` | `MATCH ... AGAINST` in natural language mode, boolean mode or with query expansion |
| MariaDB | `MariaDBTemplates` | `FullTextIndex` | same as MySQL |
| SQL Server | `SQLServer2012Templates` | `FullTextStringPath`, `SQLServerFullTextIndex` | `CONTAINS`, `FREETEXT`, `CONTAINSTABLE`, `FREETEXTTABLE` |
| SQLite (FTS5) | `SQLiteTemplates` | `FullTextStringPath`, `Fts5Table` | `MATCH`, `bm25`, `highlight`, `snippet` |

With the jar on the classpath, these plain dialect templates render the searches
(see [SQL templates extensions]({{ site.baseurl }}/tutorials/sql#sql-templates-extensions)).
Oracle Text (`CONTAINS` with `SCORE`) is not supported, and neither are
CockroachDB, SingleStore or Turso.

If you use a search with templates that do not support it, serialization fails
with `IllegalArgumentException: No pattern found for ...`.

```xml
<dependency>
  <groupId>{{ site.group_id }}</groupId>
  <artifactId>fluentq-sql-fulltext</artifactId>
  <version>{{ site.fluentq_version }}</version>
</dependency>
```

```java
SQLQueryFactory queryFactory =
    new SQLQueryFactory(new Configuration(new PostgreSQLTemplates()), dataSource);
```

Full-text search combines with the other extensions on the classpath, such as
PostGIS, on the same `PostgreSQLTemplates`.

## Search Text Is Always a Parameter

Every search method takes the search text as a `String` and binds it as a
statement parameter. This holds even if you call `setUseLiterals(true)`, so
quotes and query operators in user input cannot change the SQL statement. Each
database still parses the text with its own query syntax. Some forms report a
syntax error for unbalanced input, such as `to_tsquery`, `CONTAINS` and FTS5
`MATCH`. To accept any input, use `websearch`, natural language mode, or
`freetext`.

## Code Generation

Add `fluentq-sql-fulltext` to the `fluentq-maven-plugin` classpath:

```xml
<plugin>
  <groupId>{{ site.group_id }}</groupId>
  <artifactId>fluentq-maven-plugin</artifactId>
  <version>{{ site.fluentq_version }}</version>
  ...
  <dependencies>
    <dependency>
      <groupId>{{ site.group_id }}</groupId>
      <artifactId>fluentq-sql-fulltext</artifactId>
      <version>{{ site.fluentq_version }}</version>
    </dependency>
  </dependencies>
</plugin>
```

The generated query types then contain these fields:

| Database | Generated |
|:---------|:----------|
| PostgreSQL | `tsvector` columns as `TsVectorPath`, read as `TsVector` |
| MySQL, MariaDB | one `FullTextIndex` field per `FULLTEXT` index, named after the index: `ftTitleBody = new FullTextIndex(title, body)` |
| SQL Server | full-text indexed text columns as `FullTextStringPath`, and `fullTextIndex = new SQLServerFullTextIndex(this, title, body)` |
| SQLite | the indexed columns of an FTS5 table as `FullTextStringPath`, and `fts5 = new Fts5Table(this)` |

If you write query types by hand, declare the same fields yourself.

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
argument of each method. It must be a name like `english` or
`public.my_config`, and it is written into the SQL as `'english'::regconfig`.
This lets PostgreSQL use an expression index. Use the methods without a
configuration to fall back to `default_text_search_config`.

```java
List<String> titles = queryFactory
    .select(article.title)
    .from(article)
    .where(article.searchVector.websearch("english", userInput))
    .fetch();
```

To rank or highlight, build the `tsquery` once and reuse it:

```java
TsQueryExpression query = article.searchVector.websearchToTsQuery("english", userInput);

List<Tuple> results = queryFactory
    .select(article.title, query.headline("english", article.body, "StartSel=<b>, StopSel=</b>"))
    .from(article)
    .where(article.searchVector.matches(query))
    .orderBy(article.searchVector.rank(query).desc())
    .limit(10)
    .fetch();
```

To search a text column through an expression index, declare a `ToTsVector`
field in the query type with the same configuration as the index:

```java
public final ToTsVector bodyVector = new ToTsVector("english", body);

queryFactory.select(article.id).from(article)
    .where(article.bodyVector.plain("english", userInput))
    .fetch();
```

| Method | SQL |
|:-------|:----|
| `vector.query(config, text)` | `vector @@ to_tsquery(config, ?)` |
| `vector.plain(config, text)` | `vector @@ plainto_tsquery(config, ?)` |
| `vector.phrase(config, text)` | `vector @@ phraseto_tsquery(config, ?)` |
| `vector.websearch(config, text)` | `vector @@ websearch_to_tsquery(config, ?)` |
| `vector.toTsQuery`, `plainToTsQuery`, `phraseToTsQuery`, `websearchToTsQuery` | the `tsquery` alone |
| `vector.matches(query)` | `vector @@ query` |
| `vector.rank(query)`, `vector.rank(query, normalization)` | `ts_rank` |
| `vector.rankCd(query)`, `vector.rankCd(query, normalization)` | `ts_rank_cd` |
| `query.headline(config, document, options)` | `ts_headline` |

## MySQL and MariaDB

`MATCH` must name exactly the columns of one `FULLTEXT` index, so each index is a
field of the query type:

```sql
create table article (
  id bigint primary key,
  title varchar(200),
  body text,
  fulltext index ft_title_body (title, body));
```

```java
public final FullTextIndex ftTitleBody = new FullTextIndex(title, body);

List<String> titles = queryFactory
    .select(article.title)
    .from(article)
    .where(article.ftTitleBody.inNaturalLanguageMode(userInput))
    .orderBy(article.ftTitleBody.relevance(userInput).desc())
    .fetch();
```

The modes are `inNaturalLanguageMode`, `inBooleanMode` and `withQueryExpansion`.
Each returns a predicate whose `relevance()` is the same search used as a score.
`relevance(text)` is the natural language relevance.

## SQL Server

SQL Server needs the Full-Text Search feature. The official Linux container
images do not include it, so install the `mssql-server-fts` package. Create a
full-text catalog and index on a table with a unique key index:

```sql
create fulltext catalog article_catalog;
create fulltext index on article (title, body)
  key index pk_article on article_catalog with change_tracking auto;
```

The indexed columns are `FullTextStringPath`s. Their `contains` is the
full-text `CONTAINS` predicate instead of `LIKE`:

```java
queryFactory.select(article.id).from(article)
    .where(article.body.contains("FORMSOF(INFLECTIONAL, rank)"))
    .fetch();

queryFactory.select(article.id).from(article)
    .where(article.body.freetext(userInput))
    .fetch();
```

`fullTextIndex` searches every indexed column. Its `containsTable` and
`freetextTable` return a `FullTextTable`. Join it on its `KEY` column and sort by
its `RANK` column:

```java
FullTextTable matches = article.fullTextIndex.containsTable("search OR documents", "ft");

List<Tuple> ranked = queryFactory
    .select(article.title, matches.rank())
    .from(article)
    .innerJoin(matches.function(), matches.alias())
    .on(matches.key(Long.class).eq(article.id))
    .orderBy(matches.rank().desc())
    .fetch();
```

## SQLite FTS5

Map the FTS5 virtual table like any other table:

```sql
create virtual table article using fts5(id unindexed, title, body);
```

The indexed columns are `FullTextStringPath`s, whose `contains` is `MATCH` on
that column. The `fts5` field searches the whole table and gives the auxiliary
functions:

```java
List<Tuple> results = queryFactory
    .select(article.title, article.fts5.highlight(article.body, "<b>", "</b>"))
    .from(article)
    .where(article.fts5.match("pasta OR noodle*"))
    .orderBy(article.fts5.bm25().asc())
    .fetch();
```

A lower `bm25` score is a better match.
