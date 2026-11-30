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

import com.querydsl.core.types.ExpressionUtils;
import com.querydsl.core.types.Path;
import com.querydsl.core.types.PathImpl;
import com.querydsl.core.types.PathMetadata;
import com.querydsl.core.types.PathMetadataFactory;
import com.querydsl.core.types.Visitor;
import java.io.Serial;
import java.lang.reflect.AnnotatedElement;

/** {@code TsVectorPath} is a PostgreSQL {@code tsvector} column */
public class TsVectorPath extends TsVectorExpression implements Path<TsVector> {

  @Serial private static final long serialVersionUID = 4520733021863958410L;

  private final PathImpl<TsVector> pathMixin;

  public TsVectorPath(Path<?> parent, String property) {
    this(PathMetadataFactory.forProperty(parent, property));
  }

  public TsVectorPath(PathMetadata metadata) {
    super(ExpressionUtils.path(TsVector.class, metadata));
    this.pathMixin = (PathImpl<TsVector>) mixin;
  }

  public TsVectorPath(String var) {
    this(PathMetadataFactory.forVariable(var));
  }

  @Override
  public final <R, C> R accept(Visitor<R, C> v, C context) {
    return v.visit(pathMixin, context);
  }

  @Override
  public PathMetadata getMetadata() {
    return pathMixin.getMetadata();
  }

  @Override
  public Path<?> getRoot() {
    return pathMixin.getRoot();
  }

  @Override
  public AnnotatedElement getAnnotatedElement() {
    return pathMixin.getAnnotatedElement();
  }
}
