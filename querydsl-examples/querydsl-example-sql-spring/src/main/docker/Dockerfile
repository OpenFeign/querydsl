FROM postgis/postgis:16-3.6

RUN apt-get update \
    && apt-get install -y --no-install-recommends postgresql-16-pgvector \
    && rm -rf /var/lib/apt/lists/*

COPY src/main/sql/001_schema.sql /docker-entrypoint-initdb.d/20_schema.sql

HEALTHCHECK --interval=2s --timeout=5s --retries=60 \
    CMD pg_isready -h 127.0.0.1 -U "$POSTGRES_USER" -d "$POSTGRES_DB"
