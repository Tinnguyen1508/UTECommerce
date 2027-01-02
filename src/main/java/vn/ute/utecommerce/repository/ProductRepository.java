package vn.ute.utecommerce.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import vn.ute.utecommerce.entity.ProductEntity;

public interface ProductRepository extends JpaRepository<ProductEntity, Long> {
    List<ProductEntity> findAllByStatusOrderByCreatedAtDesc(String status);
    List<ProductEntity> findAllByAuthorIdOrderByCreatedAtDesc(Long authorId);
}
