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
package com.querydsl.sql.fulltext;

import com.querydsl.core.Tuple;
import com.querydsl.core.types.dsl.NumberPath;
import com.querydsl.sql.PrimaryKey;
import com.querydsl.sql.schema.Table;
import java.util.List;

public class QDdlArticle extends Table<Tuple> {

  public static final QDdlArticle ddlArticle = new QDdlArticle("a");

  public final NumberPath<Long> id = bigint("id");

  public final FullTextStringPath title =
      column("title", FullTextColumnTypes.varchar(200), c -> c.notNull());

  public final FullTextStringPath body = column("body", FullTextColumnTypes.text());

  public final PrimaryKey<Tuple> pk = primaryKey("pk_ddl_article", id);

  public final FullTextIndex titleAndBody = new FullTextIndex(title, body);

  public QDdlArticle(String variable) {
    super(Tuple.class, variable, null, "ddl_article");
    index(
        "ix_ddl_article_text",
        List.of(title, body),
        index -> index.using(FullTextIndexMethod.FULL_TEXT));
  }
}
