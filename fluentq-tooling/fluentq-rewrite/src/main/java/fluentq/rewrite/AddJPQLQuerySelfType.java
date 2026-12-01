/*
 * Copyright 2024, The FluentQ Team (http://www.fluentq.com/team).
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package fluentq.rewrite;

import java.util.Set;
import org.openrewrite.ExecutionContext;
import org.openrewrite.Recipe;
import org.openrewrite.Tree;
import org.openrewrite.TreeVisitor;
import org.openrewrite.internal.ListUtils;
import org.openrewrite.java.JavaIsoVisitor;
import org.openrewrite.java.tree.J;
import org.openrewrite.java.tree.Space;
import org.openrewrite.java.tree.TypeUtils;
import org.openrewrite.marker.Markers;

public class AddJPQLQuerySelfType extends Recipe {

  private static final Set<String> SELF_TYPED =
      Set.of(
          "fluentq.jpa.JPQLQuery",
          "fluentq.jpa.JPQLSubQuery",
          "com.querydsl.jpa.JPQLQuery",
          "com.querydsl.jpa.JPQLSubQuery");

  @Override
  public String getDisplayName() {
    return "Add the self type to `JPQLQuery` and `JPQLSubQuery`";
  }

  @Override
  public String getDescription() {
    return "fluentQ 8 adds a self type parameter to `JPQLQuery` and `JPQLSubQuery`. Rewrites"
        + " `JPQLQuery<T>` to `JPQLQuery<T, ?>` and `JPQLSubQuery<T>` to `JPQLSubQuery<T, ?>`.";
  }

  @Override
  public TreeVisitor<?, ExecutionContext> getVisitor() {
    return new JavaIsoVisitor<>() {
      @Override
      public J.ParameterizedType visitParameterizedType(
          J.ParameterizedType type, ExecutionContext ctx) {
        var parameterized = super.visitParameterizedType(type, ctx);
        var arguments = parameterized.getTypeParameters();
        if (arguments == null
            || arguments.size() != 1
            || getCursor().getParentTreeCursor().getValue() instanceof J.ClassDeclaration
            || !isSelfTyped(parameterized)) {
          return parameterized;
        }
        var wildcard =
            new J.Wildcard(Tree.randomId(), Space.SINGLE_SPACE, Markers.EMPTY, null, null);
        return parameterized.withTypeParameters(ListUtils.concat(arguments, wildcard));
      }

      private boolean isSelfTyped(J.ParameterizedType parameterized) {
        var attributed = TypeUtils.asFullyQualified(parameterized.getClazz().getType());
        if (attributed != null && !attributed.getFullyQualifiedName().equals("Unknown")) {
          return SELF_TYPED.contains(attributed.getFullyQualifiedName());
        }
        if (parameterized.getClazz() instanceof J.FieldAccess qualified) {
          return SELF_TYPED.contains(qualified.toString());
        }
        if (parameterized.getClazz() instanceof J.Identifier simple) {
          var unit = getCursor().firstEnclosing(J.CompilationUnit.class);
          return unit != null
              && unit.getImports().stream()
                  .anyMatch(
                      imported ->
                          SELF_TYPED.contains(imported.getTypeName())
                              && imported
                                  .getQualid()
                                  .getSimpleName()
                                  .equals(simple.getSimpleName()));
        }
        return false;
      }
    };
  }
}
