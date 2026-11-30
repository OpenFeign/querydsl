---
layout: default
title: Querying JSON
parent: Tutorials
nav_order: 11
---

# fluentQ SQL JSON

The `fluentq-sql-json` module adds type-safe queries over JSON columns. JSON
values are mapped to Jackson `JsonNode` and exposed as `JsonPath` in query types.

```xml
<dependency>
  <groupId>{{ site.group_id }}</groupId>
  <artifactId>fluentq-sql-json</artifactId>
  <version>{{ site.fluentq_version }}</version>
</dependency>
```

With the jar on the classpath, the plain dialect templates render the JSON
operators and register `JsonNodeType`, which reads and binds `JsonNode` values
(see [SQL templates extensions]({{ site.baseurl }}/tutorials/sql#sql-templates-extensions)):

| Database | SQL templates |
|:---------|:--------------|
| PostgreSQL `json` and `jsonb` | `PostgreSQLTemplates` |
| MySQL 8+ | `MySQLTemplates` |
| MariaDB 10.6+ | `MariaDBTemplates` |
| Oracle 21c+ | `OracleTemplates` |
| SQL Server 2025 | `SQLServer2012Templates` |
| H2 2.x | `H2Templates` |
| SQLite 3.38+ | `SQLiteTemplates` |

CockroachDB and SingleStore templates do not get the JSON operators yet.

```java
SQLQueryFactory queryFactory =
    new SQLQueryFactory(new Configuration(new PostgreSQLTemplates()), dataSource);

List<String> cities = queryFactory
    .select(customer.profile.pathText("$.address.city"))
    .from(customer)
    .where(customer.profile.contains("{\"tags\": [\"vip\"]}"))
    .fetch();
```

## Operations

Paths use the SQL/JSON path syntax, such as `$.address.city` or `$.tags[0]`.
Keys, indexes and paths are inlined as SQL literals, because several databases
only accept a literal path. Paths must start with `$` and must not contain a
backslash. Keys must not contain a double quote.

| Method | PostgreSQL | MySQL and MariaDB | Oracle | SQL Server | SQLite | H2 |
|:-------|:-----------|:------------------|:-------|:-----------|:-------|:---|
| `get(key)`, `get(index)` | `->` | `JSON_EXTRACT` | `JSON_QUERY` | `JSON_QUERY` | `->` | - |
| `path(path)` | `jsonb_path_query_first` | `JSON_EXTRACT` | `JSON_QUERY` | `JSON_QUERY` | `->` | - |
| `getText(key)`, `getText(index)` | `->>` | `JSON_UNQUOTE(JSON_EXTRACT)` | `JSON_VALUE` | `JSON_VALUE` | `->>` | - |
| `pathText(path)` | `jsonb_path_query_first #>> '{}'` | `JSON_UNQUOTE(JSON_EXTRACT)` | `JSON_VALUE` | `JSON_VALUE` | `->>` | - |
| `contains(json)` | `@>` | `JSON_CONTAINS` | - | - | - | - |
| `hasKey(key)` | `?` | `JSON_CONTAINS_PATH` | `JSON_EXISTS` | `JSON_PATH_EXISTS` | `json_type` | - |
| `hasPath(path)` | `jsonb_path_exists` | `JSON_CONTAINS_PATH` | `JSON_EXISTS` | `JSON_PATH_EXISTS` | `json_type` | - |
| `jsonObject()` | `jsonb_build_object` | `JSON_OBJECT` | `JSON_OBJECT` | `JSON_OBJECT` | `json_object` | `JSON_OBJECT` |
| `jsonArray(..)` | `jsonb_build_array` | `JSON_ARRAY` | `JSON_ARRAY` | `JSON_ARRAY` | `json_array` | `JSON_ARRAY` |
| `jsonArrayAgg(..)` | `jsonb_agg` | `JSON_ARRAYAGG` | `JSON_ARRAYAGG` | `JSON_ARRAYAGG` | `json_group_array` | `JSON_ARRAYAGG` |
| `jsonObjectAgg(..)` | `jsonb_object_agg` | `JSON_OBJECTAGG` | `JSON_OBJECTAGG` | `JSON_OBJECTAGG` | `json_group_object` | `JSON_OBJECTAGG` |
| `jsonTable(..)` | `jsonb_path_query` | `JSON_TABLE` | `JSON_TABLE` | `OPENJSON` | - | - |

A `-` means the database has no such function. The query then fails when it is
serialized, with an `IllegalArgumentException` that names the operation, so no
invalid SQL reaches the database.

Some differences between databases:

- On PostgreSQL, containment, existence and path operations cast to `jsonb`.
  This makes them work on `json` columns too. On a `jsonb` column the cast does
  nothing, so GIN indexes are still used.
- SQL Server `JSON_QUERY` returns only objects and arrays. Use `getText` or
  `pathText` for scalars.
- MySQL `JSON_UNQUOTE` turns a JSON `null` into the text `null`.
- The builders return `jsonb` on PostgreSQL, which does not keep the key order.

All the operations come from `JsonExpressions` and `JsonExpression`:

```java
import static fluentq.sql.json.JsonExpressions.*;

queryFactory
    .select(jsonObject().put("id", customer.id).put("name", customer.name).build())
    .from(customer)
    .fetch();

queryFactory
    .select(customer.country, jsonArrayAgg(customer.name))
    .from(customer)
    .groupBy(customer.country)
    .fetch();
```

To query a text column that holds JSON, or a column mapped to a `JsonEntity`,
wrap it with `JsonExpressions.json(expression)`.

## JSON_TABLE

`jsonTable` turns the elements of a JSON array into rows. Pass the path of the
array, not of its elements. Each column has a name, a Java type (`String`,
`Integer`, `Long`, `Double`, `BigDecimal` or `Boolean`) and a path relative to
the element:

```java
JsonTable items = jsonTable(order.document, "$.items", "item")
    .column("sku", String.class, "$.sku")
    .column("qty", Integer.class, "$.qty");

SQLQuery<Tuple> query = queryFactory
    .select(order.id, items.getString("sku"), items.getNumber("qty", Integer.class))
    .from(order);
items.addTo(query).fetch();
```

`addTo` adds the table after the sources already in the `from` clause. It uses a
comma join, or `CROSS APPLY` on SQL Server, which does not allow a correlated
comma join. PostgreSQL 16 has no `JSON_TABLE`, so a `lateral` subquery over
`jsonb_path_query` is used. A table over a constant document can also be the
only source: `queryFactory.select(..).from(items)`.

## Combining with Other Extensions

To use JSON with another extension, such as PostGIS, add these to your own
`SQLTemplates` subclass:

- The operators from `JsonOperatorSqlPatterns`
- The `JsonNodeType` custom type for your database

## Code Generation

If you add `fluentq-sql-json` to the `fluentq-maven-plugin` classpath, `json`
and `jsonb` columns are generated as `JsonPath`. Columns with an explicit type
mapping keep that mapping. MariaDB stores JSON as `longtext`, so its JSON columns
stay `StringPath`. Use `JsonExpressions.json(column)` to query them.

```xml
<plugin>
  <groupId>{{ site.group_id }}</groupId>
  <artifactId>fluentq-maven-plugin</artifactId>
  <version>{{ site.fluentq_version }}</version>
  ...
  <dependencies>
    <dependency>
      <groupId>{{ site.group_id }}</groupId>
      <artifactId>fluentq-sql-json</artifactId>
      <version>{{ site.fluentq_version }}</version>
    </dependency>
  </dependencies>
</plugin>
```
