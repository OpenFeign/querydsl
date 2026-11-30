## Querydsl Customer DAO

Querydsl Customer DAO is an example project that demonstrates some best practices on how to use Querydsl SQL on the DAO level in Spring projects.

Compared to direct JDBC usage Querydsl SQL is typesafe, closer to SQL and abstracts over SQL dialect specific differences.

This example project presents a version of Querydsl SQL usage where no generated bean types are used, but external DTO types are populated from queries.

The example runs on PostgreSQL with PostGIS and pgvector. `ProductDao.findSimilarNames` combines a JSON attribute filter, a spatial distance filter and a vector similarity sort on the plain `PostgreSQLTemplates`: having `fluentq-sql-json`, `fluentq-sql-spatial` and `fluentq-sql-vector` on the classpath is enough to enable them.

The build needs Docker: it builds `src/main/docker/Dockerfile` (the `postgis/postgis` image with pgvector added), starts it before code generation and stops it after the tests.
