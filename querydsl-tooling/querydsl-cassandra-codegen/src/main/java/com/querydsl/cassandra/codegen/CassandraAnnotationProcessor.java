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

import com.datastax.oss.driver.api.mapper.annotations.Entity;
import com.datastax.oss.driver.api.mapper.annotations.Transient;
import com.querydsl.apt.AbstractQuerydslProcessor;
import com.querydsl.apt.Configuration;
import com.querydsl.core.annotations.QueryEntities;
import com.querydsl.core.annotations.QuerySupertype;
import java.util.Collections;
import javax.annotation.processing.RoundEnvironment;
import javax.annotation.processing.SupportedAnnotationTypes;

/**
 * Annotation processor generating Querydsl query types for classes annotated with the DataStax
 * mapper's {@code @Entity}. The query types extend {@code CqlEntityPathBase} and carry the CQL
 * table and column names and the primary key layout.
 */
@SupportedAnnotationTypes({
  "com.querydsl.core.annotations.*",
  "com.datastax.oss.driver.api.mapper.annotations.*"
})
public class CassandraAnnotationProcessor extends AbstractQuerydslProcessor {

  @Override
  protected Configuration createConfiguration(RoundEnvironment roundEnv) {
    return new CassandraConfiguration(
        processingEnv,
        roundEnv,
        Collections.emptySet(),
        QueryEntities.class,
        Entity.class,
        QuerySupertype.class,
        null,
        null,
        Transient.class);
  }
}
