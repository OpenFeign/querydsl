package com.querydsl.example.dao;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.querydsl.example.dto.Product;
import com.querydsl.example.dto.ProductL10n;
import com.querydsl.example.dto.Supplier;
import java.util.Collections;
import org.geolatte.geom.codec.Wkt;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

public class ProductSearchTest extends AbstractDaoTest {

  private static final ObjectMapper MAPPER = new ObjectMapper();

  @Autowired SupplierDao supplierDao;

  @Autowired ProductDao productDao;

  @Test
  public void findsSimilarProductsOfNearbySuppliersByCategory() throws Exception {
    var berlin = saveSupplier("berlin", "SRID=4326;POINT(13.40 52.52)");
    var paris = saveSupplier("paris", "SRID=4326;POINT(2.35 48.86)");
    saveProduct("Cordless drill", berlin, "tools", 0.9f, 0.1f, 0);
    saveProduct("Hand saw", berlin, "tools", 0, 1, 0);
    saveProduct("Wood glue", berlin, "supplies", 1, 0, 0);
    saveProduct("Impact driver", paris, "tools", 1, 0, 0);

    var names =
        productDao.findProductNamesByEmbeddingSimilarity(
            new float[] {1, 0, 0}, "tools", Wkt.fromWkt("SRID=4326;POINT(13.38 52.51)"), 1.0);

    assertThat(names).containsExactly("Cordless drill", "Hand saw");
  }

  @Test
  public void roundTripsJsonGeometryAndVectorColumns() throws Exception {
    var berlin = saveSupplier("berlin", "SRID=4326;POINT(13.40 52.52)");
    var saved = saveProduct("Cordless drill", berlin, "tools", 0.9f, 0.1f, 0);

    var loaded = productDao.findById(saved.getId());

    assertThat(loaded.getAttributes().get("category").asText()).isEqualTo("tools");
    assertThat(loaded.getEmbedding()).containsExactly(0.9f, 0.1f, 0);
    assertThat(loaded.getSupplier().getLocation()).isEqualTo(berlin.getLocation());
  }

  private Supplier saveSupplier(String code, String location) {
    var supplier = new Supplier();
    supplier.setCode(code);
    supplier.setName(code);
    supplier.setLocation(Wkt.fromWkt(location));
    return supplierDao.save(supplier);
  }

  private Product saveProduct(String name, Supplier supplier, String category, float... embedding)
      throws Exception {
    var l10n = new ProductL10n();
    l10n.setLang("en");
    l10n.setName(name);

    var product = new Product();
    product.setName(name);
    product.setSupplier(supplier);
    product.setAttributes(MAPPER.readTree("{\"category\": \"" + category + "\"}"));
    product.setEmbedding(embedding);
    product.setLocalizations(Collections.singleton(l10n));
    return productDao.save(product);
  }
}
