---
layout: default
title: Querying SingleStore
parent: Tutorials
nav_order: 11
---

# Querying SingleStore

SingleStore is supported by the `querydsl-sql` module through
`SingleStoreTemplates`, `SingleStoreQuery` and `SingleStoreQueryFactory`.
Everything described in [Querying SQL]({{ site.baseurl }}/tutorials/sql) applies;
this page covers what is specific to SingleStore.

## Maven Integration

```xml
<dependency>
  <groupId>{{ site.group_id }}</groupId>
  <artifactId>querydsl-sql</artifactId>
  <version>{{ site.querydsl_version }}</version>
</dependency>

<dependency>
  <groupId>com.singlestore</groupId>
  <artifactId>singlestore-jdbc-client</artifactId>
  <version>1.2.12</version>
</dependency>
```

## Code Generation

Generate query types from the database schema with the `querydsl-maven-plugin`
`export` goal, using the SingleStore driver:

```xml
<plugin>
  <groupId>{{ site.group_id }}</groupId>
  <artifactId>querydsl-maven-plugin</artifactId>
  <version>{{ site.querydsl_version }}</version>
  <executions>
    <execution>
      <goals>
        <goal>export</goal>
      </goals>
    </execution>
  </executions>
  <configuration>
    <jdbcDriver>com.singlestore.jdbc.Driver</jdbcDriver>
    <jdbcUrl>jdbc:singlestore://localhost:3306/mydb</jdbcUrl>
    <jdbcUser>root</jdbcUser>
    <jdbcPassword>secret</jdbcPassword>
    <schemaPattern>mydb</schemaPattern>
    <packageName>com.myproject.domain</packageName>
    <targetFolder>${project.basedir}/target/generated-sources/java</targetFolder>
  </configuration>
  <dependencies>
    <dependency>
      <groupId>com.singlestore</groupId>
      <artifactId>singlestore-jdbc-client</artifactId>
      <version>1.2.12</version>
    </dependency>
  </dependencies>
</plugin>
```

SingleStore has no foreign keys and its driver rejects foreign key metadata
lookups. The exporter skips those lookups, so the generated types contain
primary keys but no `ForeignKey` members; write joins with explicit `on(...)`
conditions.

## Templates Detection

`SQLTemplatesRegistry` returns `SingleStoreTemplates` for connections made with
the SingleStore driver, which reports the product name `SingleStore`. When you
connect through MySQL Connector/J, or set `useMysqlMetadata=true` on the
SingleStore driver, the server is reported as MySQL and the registry returns
`MySQLTemplates`. Configure `SingleStoreTemplates` explicitly in that case:

```java
SQLTemplates templates = SingleStoreTemplates.builder().build();
Configuration configuration = new Configuration(templates);
SingleStoreQueryFactory queryFactory =
    new SingleStoreQueryFactory(configuration, dataSource::getConnection);
```

## Queries and DML

`SingleStoreQueryFactory` creates `SingleStoreQuery` instances and the usual
insert, update, delete and merge clauses. It also offers:

```java
// insert ignore into SURVEY ...
queryFactory.insertIgnore(survey)
    .columns(survey.id, survey.name).values(1, "Hello").execute();

// insert ... on duplicate key update NAME2 = ?
queryFactory.insertOnDuplicateKeyUpdate(survey, SQLExpressions.set(survey.name2, "Updated"))
    .columns(survey.id, survey.name).values(1, "Hello").execute();

// replace into SURVEY ...
queryFactory.replace(survey)
    .columns(survey.id, survey.name).values(1, "Hello").execute();
```

`merge(...)` is emulated with a select followed by an update or an insert,
because SingleStore has no `MERGE` statement.

`SingleStoreQuery` does not expose the MySQL-only hints of `MySQLQuery`
(`straightJoin`, `calcFoundRows`, `lockInShareMode`, buffer and priority hints).
`forUpdate()` is supported. `forShare()` is deprecated on `SingleStoreQuery` and
always throws; `forShare(true)` falls back to `forUpdate()`.

## SingleStore Constraints

- Columns of the shard key cannot be updated. Such an update fails with the
  server error `Shard-key-affecting columns cannot be updated`.
- Unique and primary keys must contain the shard key.
- `LIKE ... ESCAPE` is not supported. `SingleStoreTemplates` accepts only the
  default backslash escape, so `builder().escape(ch)` with any other character
  throws `IllegalArgumentException`, and `like(pattern, escapeChar)` fails on the
  server.
- Quantified subqueries (`> any (...)`, `> all (...)`) and row-value `in`
  subqueries are not supported.
- `corr`, `covar_pop`, `covar_samp`, `cume_dist` and the `regr_*` window
  functions are not supported.
- `update ... limit` must be constrained to a single partition.
- SingleStore applies a trailing `order by` of a `union` to its last branch, so
  `SingleStoreTemplates` wraps unions in a derived table. Branches of a union
  must therefore have unique column labels.
- The auto increment counter does not move past explicitly inserted ids, so
  generated keys can collide with ids inserted explicitly before them. Avoid
  mixing both, or run `aggregator sync auto_increment on db.table all` after
  explicit inserts. That command must run on the master aggregator.
