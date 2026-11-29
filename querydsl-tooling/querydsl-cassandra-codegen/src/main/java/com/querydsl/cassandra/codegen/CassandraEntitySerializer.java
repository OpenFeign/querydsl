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
package com.querydsl.cassandra.codegen;

import com.datastax.oss.driver.api.mapper.annotations.ClusteringColumn;
import com.datastax.oss.driver.api.mapper.annotations.CqlName;
import com.datastax.oss.driver.api.mapper.annotations.Entity;
import com.datastax.oss.driver.api.mapper.annotations.NamingStrategy;
import com.datastax.oss.driver.api.mapper.annotations.PartitionKey;
import com.datastax.oss.driver.api.mapper.entity.naming.NamingConvention;
import com.querydsl.codegen.DefaultEntitySerializer;
import com.querydsl.codegen.EntityType;
import com.querydsl.codegen.Property;
import com.querydsl.codegen.SerializerConfig;
import com.querydsl.codegen.TypeMappings;
import com.querydsl.codegen.utils.CodeWriter;
import com.querydsl.codegen.utils.model.SimpleType;
import com.querydsl.codegen.utils.model.Types;
import java.io.IOException;
import java.lang.annotation.Annotation;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import javax.annotation.processing.ProcessingEnvironment;
import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.type.MirroredTypesException;
import javax.lang.model.type.TypeKind;
import javax.lang.model.util.ElementFilter;
import javax.tools.Diagnostic.Kind;

/**
 * Serializes query types that extend {@code CqlEntityPathBase} and register the CQL names and the
 * primary key roles in their constructors.
 */
class CassandraEntitySerializer extends DefaultEntitySerializer {

  private static final String BASE_CLASS = "com.querydsl.cassandra.CqlEntityPathBase";

  private final ProcessingEnvironment processingEnvironment;

  CassandraEntitySerializer(
      TypeMappings mappings,
      Collection<String> keywords,
      ProcessingEnvironment processingEnvironment) {
    super(mappings, keywords);
    this.processingEnvironment = processingEnvironment;
  }

  @Override
  protected void introImports(CodeWriter writer, SerializerConfig config, EntityType model)
      throws IOException {
    super.introImports(writer, config, model);
    writer.importClasses(BASE_CLASS);
  }

  @Override
  protected void introClassHeader(CodeWriter writer, EntityType model) throws IOException {
    var queryType = typeMappings.getPathType(model, model, true);
    writer.suppressWarnings("this-escape");
    writer.line("@Generated(\"", getClass().getName(), "\")");
    writer.beginClass(
        queryType,
        new SimpleType(BASE_CLASS, "com.querydsl.cassandra", "CqlEntityPathBase", model));
    writer.privateStaticFinal(
        Types.LONG_P, "serialVersionUID", model.getFullName().hashCode() + "L");
  }

  @Override
  protected void constructorContent(CodeWriter writer, EntityType model) throws IOException {
    var type = processingEnvironment.getElementUtils().getTypeElement(model.getFullName());
    var hierarchy = hierarchy(type);
    var naming = naming(hierarchy);
    var tableName =
        Optional.ofNullable(type.getAnnotation(CqlName.class))
            .map(CqlName::value)
            .orElseGet(
                () -> CqlNaming.toCqlName(decapitalize(type.getSimpleName().toString()), naming));
    var keyspace = type.getAnnotation(Entity.class).defaultKeyspace();
    writer.line(
        "setTable(",
        keyspace.isEmpty() ? "null" : literal(keyspace),
        ", ",
        literal(tableName),
        ");");
    for (Property property : model.getProperties()) {
      var elements = propertyElements(hierarchy, property.getName());
      var cqlName =
          annotation(elements, CqlName.class)
              .map(CqlName::value)
              .orElseGet(() -> CqlNaming.toCqlName(property.getName(), naming));
      var names = property.getEscapedName() + ", " + literal(cqlName);
      var partitionKey = annotation(elements, PartitionKey.class);
      var clustering = annotation(elements, ClusteringColumn.class);
      if (partitionKey.isPresent()) {
        writer.line(
            "addPartitionKey(", names, ", ", String.valueOf(partitionKey.get().value()), ");");
      } else if (clustering.isPresent()) {
        writer.line(
            "addClusteringColumn(", names, ", ", String.valueOf(clustering.get().value()), ");");
      } else {
        writer.line("addColumn(", names, ");");
      }
    }
  }

  private static List<TypeElement> hierarchy(TypeElement type) {
    var hierarchy = new ArrayList<TypeElement>();
    for (var current = type;
        current != null && !current.getQualifiedName().toString().startsWith("java.");
        current = superclass(current)) {
      hierarchy.add(current);
    }
    return hierarchy;
  }

  private static TypeElement superclass(TypeElement type) {
    var superclass = type.getSuperclass();
    return superclass.getKind() == TypeKind.DECLARED
        ? (TypeElement) ((DeclaredType) superclass).asElement()
        : null;
  }

  private NamingConvention naming(List<TypeElement> hierarchy) {
    for (TypeElement type : hierarchy) {
      var strategy = type.getAnnotation(NamingStrategy.class);
      if (strategy == null) {
        continue;
      }
      if (hasCustomConverter(strategy)) {
        processingEnvironment
            .getMessager()
            .printMessage(
                Kind.ERROR,
                "@NamingStrategy(customConverterClass) is applied at runtime and cannot be used to"
                    + " generate query types; use a built-in convention or @CqlName",
                type);
      }
      if (strategy.convention().length > 0) {
        return strategy.convention()[0];
      }
    }
    return NamingConvention.SNAKE_CASE_INSENSITIVE;
  }

  private static boolean hasCustomConverter(NamingStrategy strategy) {
    try {
      return strategy.customConverterClass().length > 0;
    } catch (MirroredTypesException e) {
      return !e.getTypeMirrors().isEmpty();
    }
  }

  private static List<Element> propertyElements(List<TypeElement> hierarchy, String property) {
    var capitalized = Character.toUpperCase(property.charAt(0)) + property.substring(1);
    var accessors = List.of(property, "get" + capitalized, "is" + capitalized);
    var elements = new ArrayList<Element>();
    for (TypeElement type : hierarchy) {
      for (Element member : type.getEnclosedElements()) {
        var name = member.getSimpleName().toString();
        var isField = member.getKind() == ElementKind.FIELD && name.equals(property);
        var isAccessor =
            member.getKind() == ElementKind.METHOD
                && ElementFilter.methodsIn(List.of(member)).get(0).getParameters().isEmpty()
                && accessors.contains(name);
        if (isField || isAccessor) {
          elements.add(member);
        }
      }
    }
    return elements;
  }

  private static <A extends Annotation> Optional<A> annotation(
      List<Element> elements, Class<A> annotationType) {
    return elements.stream()
        .map(element -> element.getAnnotation(annotationType))
        .filter(a -> a != null)
        .findFirst();
  }

  private static String decapitalize(String name) {
    if (name.length() > 1 && Character.isUpperCase(name.charAt(1))) {
      return name;
    }
    return Character.toLowerCase(name.charAt(0)) + name.substring(1);
  }

  private static String literal(String value) {
    return '"' + value.replace("\\", "\\\\").replace("\"", "\\\"") + '"';
  }
}
