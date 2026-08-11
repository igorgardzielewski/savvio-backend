package com.savvio.savvio.service;

import com.savvio.savvio.dto.ShopDTO;
import com.savvio.savvio.model.Shop;
import com.savvio.savvio.repository.ShopRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ShopService {

    private final ShopRepository shopRepository;

    @Transactional(readOnly = true)
    public List<ShopDTO> searchShops(String query) {
        List<Shop> shops = shopRepository.findTop5ByNameContainingIgnoreCase(query);

        return shops.stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
    }

    public Shop getShopById(Long id) {
        return shopRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Shop not found"));
    }

    @Transactional(readOnly = true)
    public List<ShopDTO> getRandomShops() {
        List<Shop> shops = shopRepository.findTop5Random();
        return shops.stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
    }

    private ShopDTO convertToDTO(Shop shop) {
        return ShopDTO.builder()
                .id(shop.getId())
                .name(shop.getName())
                .logoUrl(shop.getLogoUrl())
                .categoryName(shop.getCategory() != null ? shop.getCategory().getName() : null)
                .categoryColor(shop.getCategory() != null ? shop.getCategory().getColor() : null)
                .build();
    }
}