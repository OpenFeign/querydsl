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
package com.querydsl.sql.schema;

import static com.querydsl.sql.schema.ForeignKeyAction.SET_NULL;

import com.querydsl.core.Tuple;
import com.querydsl.core.types.dsl.NumberPath;
import com.querydsl.core.types.dsl.StringPath;
import com.querydsl.sql.ForeignKey;
import com.querydsl.sql.PrimaryKey;

public class QCategory extends Table<Tuple> {

  public static final QCategory category = new QCategory("cat");

  public final NumberPath<Integer> id = integer("id", c -> c.notNull());

  public final NumberPath<Integer> parentId = integer("parent_id", c -> c.propertyName("parentId"));

  public final StringPath code = character("code", 4, c -> c.notNull().unique());

  public final PrimaryKey<Tuple> pk = primaryKey("pk_ddl_category", id);

  public final ForeignKey<Tuple> parentFk =
      foreignKey(
          "fk_ddl_category_parent", parentId, QCategory.class, "id", fk -> fk.onDelete(SET_NULL));

  public QCategory(String variable) {
    super(Tuple.class, variable, null, "ddl_category");
  }
}
