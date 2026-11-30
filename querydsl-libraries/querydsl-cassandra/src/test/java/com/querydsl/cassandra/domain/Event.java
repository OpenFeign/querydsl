package com.querydsl.cassandra.domain;

import com.datastax.oss.driver.api.mapper.annotations.ClusteringColumn;
import com.datastax.oss.driver.api.mapper.annotations.Computed;
import com.datastax.oss.driver.api.mapper.annotations.CqlName;
import com.datastax.oss.driver.api.mapper.annotations.Entity;
import com.datastax.oss.driver.api.mapper.annotations.PartitionKey;
import com.datastax.oss.driver.api.mapper.annotations.Transient;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Entity
@CqlName("events")
public class Event {

  @PartitionKey private String tenant;

  @PartitionKey(1)
  private Integer bucket;

  @ClusteringColumn private Instant createdAt;

  @ClusteringColumn(1)
  private Integer seq;

  private String title;

  private Integer score;

  private Status status;

  private List<String> tags;

  private Set<Integer> codes;

  private Map<String, Integer> attributes;

  @CqlName("owner_name")
  private String owner;

  @Transient private String scratch;

  @Computed("writetime(title)")
  private Long titleWriteTime;

  public Event() {}

  public Event(String tenant, Integer bucket, Instant createdAt, Integer seq, String title) {
    this.tenant = tenant;
    this.bucket = bucket;
    this.createdAt = createdAt;
    this.seq = seq;
    this.title = title;
  }

  public String getTenant() {
    return tenant;
  }

  public void setTenant(String tenant) {
    this.tenant = tenant;
  }

  public Integer getBucket() {
    return bucket;
  }

  public void setBucket(Integer bucket) {
    this.bucket = bucket;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public void setCreatedAt(Instant createdAt) {
    this.createdAt = createdAt;
  }

  public Integer getSeq() {
    return seq;
  }

  public void setSeq(Integer seq) {
    this.seq = seq;
  }

  public String getTitle() {
    return title;
  }

  public void setTitle(String title) {
    this.title = title;
  }

  public Integer getScore() {
    return score;
  }

  public void setScore(Integer score) {
    this.score = score;
  }

  public Status getStatus() {
    return status;
  }

  public void setStatus(Status status) {
    this.status = status;
  }

  public List<String> getTags() {
    return tags;
  }

  public void setTags(List<String> tags) {
    this.tags = tags;
  }

  public Set<Integer> getCodes() {
    return codes;
  }

  public void setCodes(Set<Integer> codes) {
    this.codes = codes;
  }

  public Map<String, Integer> getAttributes() {
    return attributes;
  }

  public void setAttributes(Map<String, Integer> attributes) {
    this.attributes = attributes;
  }

  public String getOwner() {
    return owner;
  }

  public void setOwner(String owner) {
    this.owner = owner;
  }

  public String getScratch() {
    return scratch;
  }

  public void setScratch(String scratch) {
    this.scratch = scratch;
  }

  public Long getTitleWriteTime() {
    return titleWriteTime;
  }

  public void setTitleWriteTime(Long titleWriteTime) {
    this.titleWriteTime = titleWriteTime;
  }

  public enum Status {
    OPEN,
    CLOSED
  }
}
