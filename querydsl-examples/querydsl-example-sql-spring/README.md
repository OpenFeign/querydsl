## Querydsl Customer DAO

Querydsl Customer DAO is an example project that demonstrates some best practices on how to use Querydsl SQL on the DAO level in Spring projects.

Compared to direct JDBC usage Querydsl SQL is typesafe, closer to SQL and abstracts over SQL dialect specific differences.

This example project presents a version of Querydsl SQL usage where no generated bean types are used, but external DTO types are populated from queries.

This example uses PostgreSQL with PostGIS and pgvector. The `ProductDao.findProductNamesByEmbeddingSimilarity` method uses three things: a JSON attribute filter, a spatial distance filter, and a vector similarity sort. These work on the plain `PostgreSQLTemplates`. You only need to add `fluentq-sql-json`, `fluentq-sql-spatial` and `fluentq-sql-vector` to your classpath to use them.

You need Docker to build this. It builds `src/main/docker/Dockerfile` (the `postgis/postgis` image with pgvector added). It starts the container before code generation and stops it after the tests finish.
