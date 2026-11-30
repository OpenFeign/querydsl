/*
 * Copyright 2015, The Querydsl Team (http://www.com.querydsl.com/team)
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
package com.querydsl.sql.codegen;

import com.querydsl.codegen.EntityType;
import com.querydsl.codegen.utils.model.Type;
import java.util.ArrayList;
import java.util.List;

/** A {@code public final} field, added to a query type after its column paths */
public record AdditionalField(Type type, String name, String value) {

  @SuppressWarnings("unchecked")
  public static List<AdditionalField> of(EntityType entityType) {
    return (List<AdditionalField>)
        entityType.getData().computeIfAbsent(AdditionalField.class, key -> new ArrayList<>());
  }
}
