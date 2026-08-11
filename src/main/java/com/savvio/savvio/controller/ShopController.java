package com.savvio.savvio.controller;

import com.savvio.savvio.dto.ShopDTO;
import com.savvio.savvio.service.ShopService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/shops")
@RequiredArgsConstructor
public class ShopController {

    private final ShopService shopService;

    @GetMapping("/search")
    public ResponseEntity<List<ShopDTO>> searchShop(@RequestParam String query) {
        if (query == null || query.trim().isEmpty()) {
            return ResponseEntity.ok(List.of());
        }
        return ResponseEntity.ok(shopService.searchShops(query));
    }
    @GetMapping("/get-random")
    public ResponseEntity<List<ShopDTO>> searchInitialShops() {
        return ResponseEntity.ok(shopService.getRandomShops());
    }
}