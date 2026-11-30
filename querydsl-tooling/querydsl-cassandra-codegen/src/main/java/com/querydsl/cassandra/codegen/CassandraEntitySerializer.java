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
import com.querydsl.codegen.utils.StringUtils;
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
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.type.MirroredTypesException;
import javax.lang.model.type.TypeKind;
import javax.tools.Diagnostic.Kind;

/**
 * Serializes query types that extend {@code CqlEntityPathBase} and register the CQL names and the
 * primary key roles in a generated {@code addMetadata()} method.
 */
class CassandraEntitySerializer extends DefaultEntitySerializer {

  private static final String BASE_CLASS = "com.querydsl.cassandra.CqlEntityPathBase";

  private final ProcessingEnvironment processingEnvironment;

  CassandraEntitySerializer(
      TypeMappings mappings,
      Collection<String> keywords,
      Class<? extends Annotation> generatedAnnotationClass,
      ProcessingEnvironment processingEnvironment) {
    super(mappings, keywords, generatedAnnotationClass);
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
    for (Annotation annotation : model.getAnnotations()) {
      writer.annotation(annotation);
    }
    writer.suppressWarnings("this-escape");
    writer.line("@", generatedAnnotationClass.getSimpleName(), "(\"", getClass().getName(), "\")");
    writer.beginClass(
        queryType,
        new SimpleType(BASE_CLASS, "com.querydsl.cassandra", "CqlEntityPathBase", model));
    writer.privateStaticFinal(
        Types.LONG_P, "serialVersionUID", model.getFullName().hashCode() + "L");
  }

  @Override
  protected void constructorContent(CodeWriter writer, EntityType model) throws IOException {
    writer.line("addMetadata();");
  }

  @Override
  protected void outro(EntityType model, CodeWriter writer) throws IOException {
    var entityElement = processingEnvironment.getElementUtils().getTypeElement(model.getFullName());
    var hierarchy = collectClassHierarchy(entityElement);
    reportCustomConverters(hierarchy);
    var namingConvention = resolveNamingConvention(hierarchy);
    var tableName =
        Optional.ofNullable(entityElement.getAnnotation(CqlName.class))
            .map(CqlName::value)
            .orElseGet(
                () ->
                    CqlNaming.toCqlName(
                        decapitalize(entityElement.getSimpleName().toString()), namingConvention));
    var keyspace = entityElement.getAnnotation(Entity.class).defaultKeyspace();

    writer.beginPublicMethod(Types.VOID, "addMetadata");
    writer.line(
        "setTable(",
        keyspace.isEmpty() ? "null" : toJavaStringLiteral(keyspace),
        ", ",
        toJavaStringLiteral(tableName),
        ");");
    for (Property property : model.getProperties()) {
      var propertyElements = findPropertyElements(hierarchy, property.getName());
      var cqlName =
          findAnnotation(propertyElements, CqlName.class)
              .map(CqlName::value)
              .orElseGet(() -> CqlNaming.toCqlName(property.getName(), namingConvention));
      var columnNameArguments = property.getEscapedName() + ", " + toJavaStringLiteral(cqlName);
      var partitionKey = findAnnotation(propertyElements, PartitionKey.class);
      var clusteringColumn = findAnnotation(propertyElements, ClusteringColumn.class);
      if (partitionKey.isPresent()) {
        writer.line(
            "addPartitionKey(",
            columnNameArguments,
            ", ",
            String.valueOf(partitionKey.get().value()),
            ");");
      } else if (clusteringColumn.isPresent()) {
        writer.line(
            "addClusteringColumn(",
            columnNameArguments,
            ", ",
            String.valueOf(clusteringColumn.get().value()),
            ");");
      } else {
        writer.line("addColumn(", columnNameArguments, ");");
      }
    }
    writer.end();
    super.outro(model, writer);
  }

  private static List<TypeElement> collectClassHierarchy(TypeElement type) {
    var hierarchy = new ArrayList<TypeElement>();
    for (var current = type;
        current != null && !current.getQualifiedName().toString().startsWith("java.");
        current = findSuperclassElement(current)) {
      hierarchy.add(current);
    }
    return hierarchy;
  }

  private static TypeElement findSuperclassElement(TypeElement type) {
    var superclassMirror = type.getSuperclass();
    return superclassMirror.getKind() == TypeKind.DECLARED
        ? (TypeElement) ((DeclaredType) superclassMirror).asElement()
        : null;
  }

  private void reportCustomConverters(List<TypeElement> hierarchy) {
    for (TypeElement type : hierarchy) {
      var strategy = type.getAnnotation(NamingStrategy.class);
      if (strategy != null && hasCustomConverter(strategy)) {
        processingEnvironment
            .getMessager()
            .printMessage(
                Kind.ERROR,
                "@NamingStrategy(customConverterClass) is applied at runtime and cannot be used to"
                    + " generate query types; use a built-in convention or @CqlName",
                type);
      }
    }
  }

  private static boolean hasCustomConverter(NamingStrategy strategy) {
    try {
      return strategy.customConverterClass().length > 0;
    } catch (MirroredTypesException e) {
      return !e.getTypeMirrors().isEmpty();
    }
  }

  private static NamingConvention resolveNamingConvention(List<TypeElement> hierarchy) {
    for (TypeElement type : hierarchy) {
      var strategy = type.getAnnotation(NamingStrategy.class);
      if (strategy != null && strategy.convention().length > 0) {
        return strategy.convention()[0];
      }
    }
    return NamingConvention.SNAKE_CASE_INSENSITIVE;
  }

  private static List<Element> findPropertyElements(
      List<TypeElement> hierarchy, String propertyName) {
    var capitalized = StringUtils.capitalize(propertyName);
    var accessorNames = List.of(propertyName, "get" + capitalized, "is" + capitalized);
    var propertyElements = new ArrayList<Element>();
    for (TypeElement type : hierarchy) {
      for (Element member : type.getEnclosedElements()) {
        var memberName = member.getSimpleName().toString();
        var isField = member.getKind() == ElementKind.FIELD && memberName.equals(propertyName);
        var isAccessor =
            member instanceof ExecutableElement method
                && member.getKind() == ElementKind.METHOD
                && method.getParameters().isEmpty()
                && accessorNames.contains(memberName);
        if (isField || isAccessor) {
          propertyElements.add(member);
        }
      }
    }
    return propertyElements;
  }

  private static <A extends Annotation> Optional<A> findAnnotation(
      List<Element> elements, Class<A> annotationType) {
    return elements.stream()
        .map(element -> element.getAnnotation(annotationType))
        .filter(annotation -> annotation != null)
        .findFirst();
  }

  private static String decapitalize(String name) {
    if (name.length() > 1 && Character.isUpperCase(name.charAt(1))) {
      return name;
    }
    return Character.toLowerCase(name.charAt(0)) + name.substring(1);
  }

  static String toJavaStringLiteral(String text) {
    var literal = new StringBuilder("\"");
    for (var i = 0; i < text.length(); i++) {
      var c = text.charAt(i);
      switch (c) {
        case '\\' -> literal.append("\\\\");
        case '"' -> literal.append("\\\"");
        case '\n' -> literal.append("\\n");
        case '\r' -> literal.append("\\r");
        case '\t' -> literal.append("\\t");
        default -> {
          if (c < 0x20 || c == 0x7f) {
            literal.append("\\u%04x".formatted((int) c));
          } else {
            literal.append(c);
          }
        }
      }
    }
    return literal.append('"').toString();
  }
}
