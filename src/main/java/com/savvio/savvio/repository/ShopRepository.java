package com.savvio.savvio.repository;

import com.savvio.savvio.model.Shop;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ShopRepository extends JpaRepository<Shop, Long> {
    boolean existsByName(String name);
    List<Shop> findTop5ByNameContainingIgnoreCase(String name);
    @Query(value = "SELECT * FROM shop ORDER BY RANDOM() LIMIT 5", nativeQuery = true)
    List<Shop> findTop5Random();
}