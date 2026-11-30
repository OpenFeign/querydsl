package com.querydsl.example.dao;

import com.querydsl.example.dto.Product;
import fluentq.core.types.Predicate;
import java.util.List;
import org.geolatte.geom.Geometry;

public interface ProductDao {

  Product findById(long id);

  List<Product> findAll(Predicate... where);

  List<String> findProductNamesByEmbeddingSimilarity(
      float[] embedding,
      String category,
      Geometry<?> supplierSearchPoint,
      double maxSupplierDistance);

  Product save(Product p);

  long count();

  void delete(Product p);
}
