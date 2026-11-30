/*
 * Copyright 2015, The Querydsl Team (http://www.querydsl.com/team)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 * http://www.apache.org/licenses/LICENSE-2.0
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.querydsl.sql.vector;

import com.querydsl.core.Tuple;
import com.querydsl.core.types.dsl.NumberPath;
import com.querydsl.sql.PrimaryKey;
import com.querydsl.sql.schema.Table;
import com.querydsl.vector.VectorPath;
import java.util.List;

public class QEmbedding extends Table<Tuple> {

  public static final QEmbedding embedding = new QEmbedding("e", true);

  public static final QEmbedding unindexed = new QEmbedding("e", false);

  public final NumberPath<Long> id = bigint("id");

  public final VectorPath vector = column("vector", VectorColumnTypes.vector(3), c -> c.notNull());

  public final PrimaryKey<Tuple> pk = primaryKey("pk_ddl_embedding", id);

  public QEmbedding(String variable, boolean indexed) {
    super(Tuple.class, variable, null, "ddl_embedding");
    if (indexed) {
      index(
          "ix_ddl_embedding_vector",
          List.of(vector),
          index -> index.using(VectorIndexMethod.COSINE));
    }
  }
}
