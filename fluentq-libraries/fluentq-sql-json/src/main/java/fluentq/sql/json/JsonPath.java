/*
 * Copyright 2015, The FluentQ Team (http://www.fluentq.com/team)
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
package fluentq.sql.json;

import com.fasterxml.jackson.databind.JsonNode;
import fluentq.core.types.ExpressionUtils;
import fluentq.core.types.Path;
import fluentq.core.types.PathImpl;
import fluentq.core.types.PathMetadata;
import fluentq.core.types.PathMetadataFactory;
import fluentq.core.types.Visitor;
import java.lang.reflect.AnnotatedElement;

/** {@code JsonPath} is a JSON column. Code generation maps json and jsonb columns to it. */
public class JsonPath extends JsonExpression implements Path<JsonNode> {

  private static final long serialVersionUID = -4385519218302587371L;

  private final PathImpl<JsonNode> pathMixin;

  public JsonPath(Path<?> parent, String property) {
    this(PathMetadataFactory.forProperty(parent, property));
  }

  public JsonPath(PathMetadata metadata) {
    super(ExpressionUtils.path(JsonNode.class, metadata));
    this.pathMixin = (PathImpl<JsonNode>) mixin;
  }

  public JsonPath(String var) {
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
