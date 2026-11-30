package com.querydsl.example.dao;

import com.querydsl.example.dto.Supplier;
import fluentq.core.types.Predicate;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface SupplierDao {

  Mono<Supplier> findById(long id);

  Flux<Supplier> findAll(Predicate... where);

  Mono<Supplier> save(Supplier s);

  Mono<Long> count();

  Mono<Void> delete(Supplier s);
}
