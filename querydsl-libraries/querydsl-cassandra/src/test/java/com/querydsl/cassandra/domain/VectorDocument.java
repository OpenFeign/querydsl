package com.querydsl.cassandra.domain;

import com.datastax.oss.driver.api.mapper.annotations.CqlName;
import com.datastax.oss.driver.api.mapper.annotations.Entity;
import com.datastax.oss.driver.api.mapper.annotations.PartitionKey;

@Entity
@CqlName("vector_documents")
public record VectorDocument(@PartitionKey Integer id, String title, float[] embedding) {}
