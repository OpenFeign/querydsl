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

import com.datastax.oss.driver.api.mapper.annotations.Computed;
import com.datastax.oss.driver.api.mapper.annotations.Entity;
import com.datastax.oss.driver.api.mapper.annotations.Transient;
import com.querydsl.apt.APTOptions;
import com.querydsl.apt.DefaultConfiguration;
import com.querydsl.codegen.GeneratedAnnotationResolver;
import com.querydsl.codegen.Serializer;
import com.querydsl.core.annotations.QueryEntities;
import com.querydsl.core.annotations.QuerySupertype;
import com.querydsl.core.annotations.QueryType;
import java.util.Collections;
import javax.annotation.processing.ProcessingEnvironment;
import javax.annotation.processing.RoundEnvironment;
import javax.lang.model.element.Element;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.VariableElement;

class CassandraConfiguration extends DefaultConfiguration {

  private final ProcessingEnvironment processingEnvironment;

  CassandraConfiguration(ProcessingEnvironment processingEnvironment, RoundEnvironment roundEnv) {
    super(
        processingEnvironment,
        roundEnv,
        Collections.emptySet(),
        QueryEntities.class,
        Entity.class,
        QuerySupertype.class,
        null,
        null,
        Transient.class);
    this.processingEnvironment = processingEnvironment;
  }

  @Override
  public Serializer getEntitySerializer() {
    var generatedAnnotationClass =
        GeneratedAnnotationResolver.resolve(
            processingEnvironment.getOptions().get(APTOptions.QUERYDSL_GENERATED_ANNOTATION_CLASS));
    return new CassandraEntitySerializer(
        getTypeMappings(), getKeywords(), generatedAnnotationClass, processingEnvironment);
  }

  @Override
  public boolean isBlockedField(VariableElement field) {
    return super.isBlockedField(field) || isComputed(field);
  }

  @Override
  public boolean isBlockedGetter(ExecutableElement getter) {
    return super.isBlockedGetter(getter) || isComputed(getter);
  }

  private static boolean isComputed(Element element) {
    return element.getAnnotation(QueryType.class) == null
        && element.getAnnotation(Computed.class) != null;
  }
}
