---
layout: default
title: Querying Vectors
parent: Tutorials
nav_order: 10
---

# Querydsl Vector

The Vector modules add type-safe similarity search over embedding columns.
Vectors are mapped to `float[]` and exposed as `VectorPath` in query types.

| Database | SQL templates | JPA (Hibernate) |
|:---------|:--------------|:----------------|
| PostgreSQL + [pgvector](https://github.com/pgvector/pgvector) | `PGvectorTemplates` | yes |
| CockroachDB 24.2+ | `CockroachDBVectorTemplates` | yes |
| Oracle 23ai | `OracleVectorTemplates` | yes |
| Db2 12.1.2+ | `DB2VectorTemplates` | yes |
| SQL Server 2025 | `SQLServerVectorTemplates` | yes, except `l1Distance` |
| MariaDB 11.7+ | `MariaDBVectorTemplates` | `l2Distance` and `cosineDistance` only |
| SingleStore 8.5+ | `SingleStoreVectorTemplates` | no |
| MySQL 9 | `MySQLVectorTemplates` | storage and `dimensionCount` only |
| DuckDB (`FLOAT[n]` arrays) | `DuckDBVectorTemplates` | no |

Lucene 10 indexes use `LuceneExpressions.knn` instead of these distance methods. See
[Vector search]({{ site.baseurl }}/tutorials/lucene#vector-search) in the Lucene tutorial.

## Operations

| Method | pgvector | Oracle and Db2 | SQL Server | MariaDB | SingleStore | DuckDB |
|:-------|:---------|:---------------|:-----------|:--------|:------------|:-------|
| `l2Distance` | `<->` | `VECTOR_DISTANCE(.., EUCLIDEAN)` | `VECTOR_DISTANCE('euclidean', ..)` | `VEC_DISTANCE_EUCLIDEAN` | `EUCLIDEAN_DISTANCE` | `ARRAY_DISTANCE` |
| `l2SquaredDistance` | `(<->)^2` | `VECTOR_DISTANCE(.., EUCLIDEAN_SQUARED)` | `SQUARE(VECTOR_DISTANCE('euclidean', ..))` | `POWER(VEC_DISTANCE_EUCLIDEAN, 2)` | `POWER(EUCLIDEAN_DISTANCE, 2)` | `POWER(ARRAY_DISTANCE, 2)` |
| `cosineDistance` | `<=>` | `VECTOR_DISTANCE(.., COSINE)` | `VECTOR_DISTANCE('cosine', ..)` | `VEC_DISTANCE_COSINE` | computed from `DOT_PRODUCT` | `ARRAY_COSINE_DISTANCE` |
| `innerProduct` | `(<#>) * -1` | `VECTOR_DISTANCE(.., DOT) * -1` | `VECTOR_DISTANCE('dot', ..) * -1` | - | `DOT_PRODUCT` | `ARRAY_INNER_PRODUCT` |
| `negativeInnerProduct` | `<#>` | `VECTOR_DISTANCE(.., DOT)` | `VECTOR_DISTANCE('dot', ..)` | - | `DOT_PRODUCT * -1` | `ARRAY_NEGATIVE_INNER_PRODUCT` |
| `l1Distance` | `<+>` | `VECTOR_DISTANCE(.., MANHATTAN)` | - | - | - | - |
| `dimensionCount` | `vector_dims` | `VECTOR_DIMENSION_COUNT` | `VECTORPROPERTY(.., 'Dimensions')` | `LENGTH(..) DIV 4` | `VECTOR_NUM_ELEMENTS` | `ARRAY_LENGTH` |
| `l2Norm` | `vector_norm` | `VECTOR_NORM` | `VECTOR_NORM(.., 'norm2')` | - | `SQRT(DOT_PRODUCT(v, v))` | `SQRT(ARRAY_INNER_PRODUCT(v, v))` |

A `-` means the database has no such function, so the query fails.
SingleStore has no cosine distance function, so `cosineDistance` divides the dot
product by both norms. No vector index can serve it; normalize your embeddings
and sort by `negativeInnerProduct` to use one.

CockroachDB uses the pgvector operators, except for `l1Distance`. CockroachDB
has no `<+>` operator, so `l1Distance` renders as `l1_distance(..)`.

MySQL 9 stores `VECTOR` columns, and `MySQLVectorTemplates` reads and writes
them and renders `dimensionCount` as `VECTOR_DIM`. MySQL Community has no
distance function: [`DISTANCE`](https://dev.mysql.com/doc/refman/9.7/en/vector-functions.html)
ships only with HeatWave. So with SQL, every distance, `innerProduct` and
`l2Norm` fails with `No pattern found` when the query is serialized. With JPA,
Hibernate renders `DISTANCE` and MySQL Community rejects it.

You can use a `float[]` or another vector expression for each distance. Use
`VectorExpressions.createConstantVector(float[])` to turn a value into an
expression. For example, use `createConstantVector(question).dimensionCount()`.
In JPA, you must compare a constant with a vector property. This is because
Hibernate cannot figure out the type of a standalone array parameter. Sort by
distance in ascending order to find the nearest neighbours first. On pgvector,
using the operator form allows PostgreSQL to use HNSW and IVFFlat indexes.

## SQL

```xml
<dependency>
  <groupId>{{ site.group_id }}</groupId>
  <artifactId>querydsl-sql-vector</artifactId>
  <version>{{ site.querydsl_version }}</version>
</dependency>
```

Use the vector templates for your database instead of the plain dialect
templates:

```java
SQLQueryFactory queryFactory =
    new SQLQueryFactory(new Configuration(new PGvectorTemplates()), dataSource);

float[] question = embeddingModel.embed("how do I reset my password?");
List<String> titles = queryFactory
    .select(document.title)
    .from(document)
    .orderBy(document.embedding.cosineDistance(question).asc())
    .limit(5)
    .fetch();
```

To use vectors with other extensions like PostGIS, add these things to your own
`SQLTemplates` subclass:

- The operators from `VectorOperatorSqlPatterns`
- The `PGvectorType` custom type

The Db2 driver cannot send vector parameters, so `DB2VectorType` sends each
vector as text wrapped in `VECTOR(?, n, FLOAT32)`. SingleStore rejects untyped
binary vectors, so `SingleStoreVectorType` casts each one with `? :> VECTOR(n)`. SQL Server needs the
`mssql-jdbc` driver, which provides `microsoft.sql.Vector`.

DuckDB stores vectors in fixed-size `FLOAT[n]` columns. The driver sends arrays
as variable-size lists, so `DuckDBVectorType` casts each parameter with
`CAST(CAST(? AS FLOAT[]) AS FLOAT[n])`. Code generation does not recognize `FLOAT[n]` columns as
vectors, so declare the `VectorPath` in your query type yourself.

### Code Generation

If you add `querydsl-sql-vector` to the `querydsl-maven-plugin` classpath,
`vector` columns are generated as `VectorPath`. This also works alongside
`querydsl-sql-spatial`:

```xml
<plugin>
  <groupId>{{ site.group_id }}</groupId>
  <artifactId>querydsl-maven-plugin</artifactId>
  <version>{{ site.querydsl_version }}</version>
  ...
  <dependencies>
    <dependency>
      <groupId>{{ site.group_id }}</groupId>
      <artifactId>querydsl-sql-vector</artifactId>
      <version>{{ site.querydsl_version }}</version>
    </dependency>
  </dependencies>
</plugin>
```

## JPA

Map the column with [Hibernate Vector](https://docs.jboss.org/hibernate/orm/current/userguide/html_single/Hibernate_User_Guide.html#vector-module)
and add `querydsl-vector` to the annotation processor path:

```java
@Entity
public class Document {
  @Id Long id;
  String title;

  @JdbcTypeCode(SqlTypes.VECTOR)
  @Array(length = 1536)
  float[] embedding;
}
```

```xml
<plugin>
  <groupId>org.apache.maven.plugins</groupId>
  <artifactId>maven-compiler-plugin</artifactId>
  <configuration>
    <annotationProcessorPaths>
      <path>
        <groupId>{{ site.group_id }}</groupId>
        <artifactId>querydsl-apt</artifactId>
        <version>{{ site.querydsl_version }}</version>
        <classifier>jpa</classifier>
      </path>
      <path>
        <groupId>{{ site.group_id }}</groupId>
        <artifactId>querydsl-vector</artifactId>
        <version>{{ site.querydsl_version }}</version>
      </path>
    </annotationProcessorPaths>
  </configuration>
</plugin>
```

If you put `querydsl-vector` in the processor path, every `float[]` property is
generated as a `VectorPath`. If you add `org.hibernate.orm:hibernate-vector` and
`querydsl-vector` at runtime, `HQLTemplates` renders the `hibernate-vector`
functions:

```java
List<Document> nearest = queryFactory
    .selectFrom(document)
    .orderBy(document.embedding.l2Distance(question).asc())
    .limit(10)
    .fetch();
```

## Cassandra

Cassandra 5 stores `vector<float, n>` columns, which `querydsl-cassandra` maps to `float[]`.
Add `querydsl-vector` next to `querydsl-cassandra-codegen` in `annotationProcessorPaths` to
generate them as `VectorPath`.

CQL has no distance functions, so `l2Distance`, `cosineDistance` and the other `VectorExpression`
methods fail with an `UnsupportedOperationException`. Use these instead:

- `orderByAnnOf(column, vector)` renders `ORDER BY column ANN OF ?`. It needs an SAI index on the
  column, whose `similarity_function` decides the metric, and a `limit`. It cannot be combined
  with `orderBy`, `groupBy` or `perPartitionLimit`.
- `CqlVectorExpressions.similarityCosine`, `similarityEuclidean` and `similarityDotProduct` render
  the CQL similarity functions in the select clause. They return a `Float` score between 0 and 1,
  where 1 is the most similar.

```java
session.execute("create index on documents (embedding) using 'sai'"
    + " with options = {'similarity_function': 'cosine'}");

List<Tuple> nearest = factory
    .select(document.title, similarityCosine(document.embedding, question))
    .from(document)
    .orderByAnnOf(document.embedding, question)
    .limit(5)
    .fetch();
```

Cassandra also rejects ANN queries that filter on columns without an SAI index, and ANN queries
with paging, aggregates or a consistency level above `ONE`.

## `float[]` Is Reserved for Vectors

With `querydsl-vector` on the processor path, other `float[]` properties lose
`ArrayPath`. Under any of the vector templates, every `float[]` binds as a
vector. To map a `real[]` column, register its type
explicitly:

```java
configuration.register("table", "column", new ArrayType<>(float[].class, "real"));
```
