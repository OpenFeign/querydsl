package com.querydsl.example.dao;

import static com.querydsl.example.sql.QProduct.product;
import static com.querydsl.example.sql.QProductL10n.productL10n;
import static com.querydsl.example.sql.QSupplier.supplier;
import static fluentq.core.types.Projections.bean;

import com.querydsl.example.dto.Product;
import com.querydsl.example.dto.ProductL10n;
import com.querydsl.example.dto.Supplier;
import fluentq.core.dml.StoreClause;
import fluentq.core.group.GroupBy;
import fluentq.core.types.Predicate;
import fluentq.core.types.QBean;
import fluentq.sql.SQLQueryFactory;
import java.util.List;
import org.geolatte.geom.Geometry;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

@Transactional
public class ProductDaoImpl implements ProductDao {

  @Autowired SQLQueryFactory queryFactory;

  final QBean<ProductL10n> productL10nBean =
      bean(ProductL10n.class, productL10n.description, productL10n.lang, productL10n.name);

  final QBean<Product> productBean =
      bean(
          Product.class,
          product.id,
          product.name,
          product.otherProductDetails,
          product.price,
          product.attributes,
          product.embedding,
          bean(Supplier.class, supplier.all()).as("supplier"),
          GroupBy.set(productL10nBean).as("localizations"));

  @Override
  public Product findById(long id) {
    var persons = findAll(product.id.eq(id));
    return persons.isEmpty() ? null : persons.get(0);
  }

  @Override
  public List<Product> findAll(Predicate... where) {
    return queryFactory
        .from(product)
        .innerJoin(product.supplierFk, supplier)
        .innerJoin(product._productFk, productL10n)
        .where(where)
        .transform(GroupBy.groupBy(product.id).list(productBean));
  }

  @Override
  public List<String> findProductNamesByEmbeddingSimilarity(
      float[] embedding,
      String category,
      Geometry<?> supplierSearchPoint,
      double maxSupplierDistance) {
    return queryFactory
        .select(product.name)
        .from(product)
        .innerJoin(product.supplierFk, supplier)
        .where(
            product.attributes.getText("category").eq(category),
            supplier.location.distance(supplierSearchPoint).loe(maxSupplierDistance))
        .orderBy(product.embedding.cosineDistance(embedding).asc())
        .fetch();
  }

  private <T extends StoreClause<T>> T populate(T dml, Product p) {
    return dml.set(product.name, p.getName())
        .set(product.otherProductDetails, p.getOtherProductDetails())
        .set(product.price, p.getPrice())
        .set(product.attributes, p.getAttributes())
        .set(product.embedding, p.getEmbedding())
        .set(product.supplierId, p.getSupplier().getId());
  }

  @Override
  public Product save(Product p) {
    var id = p.getId();

    if (id == null) {
      id = populate(queryFactory.insert(product), p).executeWithKey(product.id);
      p.setId(id);
    } else {
      populate(queryFactory.update(product), p).where(product.id.eq(id)).execute();

      // delete l10n rows
      queryFactory.delete(productL10n).where(productL10n.productId.eq(id)).execute();
    }

    var insert = queryFactory.insert(productL10n);
    for (ProductL10n l10n : p.getLocalizations()) {
      insert
          .set(productL10n.productId, id)
          .set(productL10n.description, l10n.getDescription())
          .set(productL10n.lang, l10n.getLang())
          .set(productL10n.name, l10n.getName())
          .addBatch();
    }
    insert.execute();

    return p;
  }

  @Override
  public long count() {
    return queryFactory.from(product).fetchCount();
  }

  @Override
  public void delete(Product p) {
    // TODO use combined delete clause
    queryFactory.delete(productL10n).where(productL10n.productId.eq(p.getId())).execute();

    queryFactory.delete(product).where(product.id.eq(p.getId())).execute();
  }
}
