---
layout: default
title: LATERAL, Arrays and TABLESAMPLE
parent: Tutorials
nav_order: 11
---

# LATERAL Joins, SQL Arrays and TABLESAMPLE

These `querydsl-sql` features map to SQL that only some databases support. A dialect
without support fails with an `UnsupportedOperationException` (LATERAL and TABLESAMPLE)
or an `IllegalArgumentException` naming the missing operator (array operations) when the
query is serialized, instead of sending SQL the database would reject.

| Feature | PostgreSQL | MySQL 8.0.14+ | Oracle 12c+ | DB2 | SQL Server | H2 | HSQLDB |
|:--------|:-----------|:--------------|:------------|:----|:-----------|:---|:-------|
| `lateral()` | yes | yes | yes | yes | `CROSS APPLY` / `OUTER APPLY` | no | yes |
| `tableSample(SYSTEM, ...)` | yes | no | `SAMPLE BLOCK` | yes | yes | no | no |
| `tableSample(BERNOULLI, ...)` | yes | no | `SAMPLE` | yes | no | no | no |
| array element, `cardinality`, `any`, `all`, `array_agg`, `unnest` | yes | no | no | no | no | yes | yes |
| array `append` | yes | no | no | no | no | yes | no |
| array `concat` | yes | no | no | no | no | yes | yes |
| `@>`, `<@`, `&&`, `array_length` | yes | no | no | no | no | no | no |

MariaDB has no LATERAL support, so `MariaDBTemplates` rejects it.

## LATERAL Joins

Call `lateral()` right after a join to make its subquery or table function see the
sources before it. `crossJoin` adds a source without a join condition.

```java
QEmployee employee = QEmployee.employee;
QEmployee sub = new QEmployee("sub");
Path<Object> x = Expressions.path(Object.class, "x");
NumberPath<Integer> subId = Expressions.numberPath(Integer.class, x, "sub_id");

List<Tuple> rows = queryFactory.select(employee.id, subId)
    .from(employee)
    .leftJoin(
        SQLExpressions.select(sub.id.as("sub_id"))
            .from(sub)
            .where(sub.superiorId.eq(employee.id)),
        x)
    .lateral()
    .fetch();
```

On PostgreSQL this renders

```sql
select e.ID, x.sub_id
from EMPLOYEE e
left join lateral (select sub.ID as sub_id
from EMPLOYEE sub
where sub.SUPERIOR_ID = e.ID) as x
on 1 = 1
```

An inner or left lateral join without an `on(...)` condition joins on `1 = 1`, which
keeps the query portable to SQL Server. There, `crossJoin`, `join` and `innerJoin` render
`CROSS APPLY` and `leftJoin` renders `OUTER APPLY`. APPLY takes no join condition, so on
SQL Server `on(...)` together with `lateral()` fails; filter inside the subquery instead.
Right and full joins cannot be lateral.

## SQL Arrays

The SQL code generator maps array columns, such as PostgreSQL `integer[]`, to
`SQLArrayPath`. It extends the `SimplePath` that earlier versions generated, so existing
code keeps compiling. `SQLArrayPath` and the results of array functions implement
`SQLArrayExpression`:

```java
QArticle article = QArticle.article;

// element access is one-based, as in SQL
queryFactory.select(article.tags.element(1)).from(article).fetch();

// cardinality(tags)
queryFactory.select(article.tags.cardinality()).from(article).fetch();

// :tag = any(tags), and an array parameter instead of a long IN list
queryFactory.selectFrom(article).where(Expressions.asString("sql").eq(article.tags.any()));
queryFactory.selectFrom(article).where(article.id.eq(SQLArrayExpressions.any(new Long[] {1L, 2L})));

// array_append, array_cat and array_agg with an order
queryFactory.select(article.tags.append("new")).from(article).fetch();
queryFactory.select(article.tags.concat(new String[] {"a", "b"})).from(article).fetch();
queryFactory.select(SQLArrayExpressions.arrayAgg(article.title, article.title.asc()))
    .from(article)
    .fetchOne();
```

PostgreSQL also has containment, overlap and per-dimension length:

```java
// tags @> ?, tags <@ ?, tags && ?
queryFactory.selectFrom(article).where(article.tags.contains(new String[] {"sql"}));
queryFactory.selectFrom(article).where(article.tags.containedBy(new String[] {"sql", "java"}));
queryFactory.selectFrom(article).where(article.tags.overlaps(new String[] {"sql", "jpa"}));

// array_length(tags, 1)
queryFactory.select(article.tags.length(1)).from(article).fetch();
```

### unnest

`SQLArrayExpressions.unnest(array, alias)` expands an array into a table source with one
column, named after the alias. Combine it with `lateral()` to expand a column of each row:

```java
StringPath tag = Expressions.stringPath("tag");

queryFactory.select(article.id, tag)
    .from(article)
    .crossJoin(SQLArrayExpressions.unnest(article.tags, tag))
    .lateral()
    .fetch();
```

```sql
select a.ID, tag
from ARTICLE a, lateral unnest(a.TAGS) as tag(tag)
```

PostgreSQL and HSQLDB also accept the correlated `unnest` without `lateral()`. H2 only
unnests arrays that do not reference other sources, such as array parameters. HSQLDB
cannot infer the type of array parameters in `any`, `all` and `unnest`, so use columns or
array expressions there.

## TABLESAMPLE

`tableSample` samples the table of the preceding `from` or join, by percentage and with an
optional seed that makes the sample repeatable:

```java
queryFactory.selectFrom(employee)
    .tableSample(TableSampleMethod.BERNOULLI, 10)
    .fetch();

queryFactory.selectFrom(employee)
    .tableSample(TableSampleMethod.SYSTEM, 2.5, 42)
    .fetch();
```

| Dialect | `tableSample(SYSTEM, 2.5, 42)` |
|:--------|:-------------------------------|
| PostgreSQL, DB2 | `from EMPLOYEE e tablesample system (2.5) repeatable (42)` |
| SQL Server | `from EMPLOYEE e tablesample system (2.5 percent) repeatable (42)` |
| Oracle | `from EMPLOYEE sample block (2.5) seed (42) e` |

`SYSTEM` samples pages or blocks and `BERNOULLI` samples rows. SQL Server only supports
`SYSTEM`. Oracle rejects a sample of 100 percent, so a 100 percent sample omits the clause
there.
