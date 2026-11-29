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
import com.querydsl.apt.DefaultConfiguration;
import com.querydsl.codegen.Serializer;
import java.lang.annotation.Annotation;
import java.util.Collection;
import javax.annotation.processing.ProcessingEnvironment;
import javax.annotation.processing.RoundEnvironment;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.VariableElement;

class CassandraConfiguration extends DefaultConfiguration {

  private final ProcessingEnvironment processingEnvironment;

  CassandraConfiguration(
      ProcessingEnvironment processingEnvironment,
      RoundEnvironment roundEnv,
      Collection<String> keywords,
      Class<? extends Annotation> entitiesAnn,
      Class<? extends Annotation> entityAnn,
      Class<? extends Annotation> superTypeAnn,
      Class<? extends Annotation> embeddableAnn,
      Class<? extends Annotation> embeddedAnn,
      Class<? extends Annotation> skipAnn) {
    super(
        processingEnvironment,
        roundEnv,
        keywords,
        entitiesAnn,
        entityAnn,
        superTypeAnn,
        embeddableAnn,
        embeddedAnn,
        skipAnn);
    this.processingEnvironment = processingEnvironment;
  }

  @Override
  public Serializer getEntitySerializer() {
    return new CassandraEntitySerializer(getTypeMappings(), getKeywords(), processingEnvironment);
  }

  @Override
  public boolean isBlockedField(VariableElement field) {
    return super.isBlockedField(field) || field.getAnnotation(Computed.class) != null;
  }

  @Override
  public boolean isBlockedGetter(ExecutableElement getter) {
    return super.isBlockedGetter(getter) || getter.getAnnotation(Computed.class) != null;
  }

  @Override
  public boolean isValidField(VariableElement field) {
    return super.isValidField(field) && field.getAnnotation(Computed.class) == null;
  }

  @Override
  public boolean isValidGetter(ExecutableElement getter) {
    return super.isValidGetter(getter) && getter.getAnnotation(Computed.class) == null;
  }
}
