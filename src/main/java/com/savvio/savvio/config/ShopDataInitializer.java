package com.savvio.savvio.config;

import com.savvio.savvio.model.Shop;
import com.savvio.savvio.model.ShopCategory;
import com.savvio.savvio.repository.ShopCategoryRepository;
import com.savvio.savvio.repository.ShopRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class ShopDataInitializer implements CommandLineRunner {

    private final ShopCategoryRepository shopCategoryRepository;
    private final ShopRepository shopRepository;

    record CategoryData(String name, String color) {}
    record ShopData(String name, String categoryName, String logo) {}

    @Override
    @Transactional
    public void run(String... args) throws Exception {
        if (shopCategoryRepository.count() > 0) {
            System.out.println("shops data already initialized");
            return;
        }

        System.out.println("initializing shop data");

        List<CategoryData> categoriesData = List.of(
                new CategoryData("Groceries", "#4CAF50"),
                new CategoryData("Fast Food", "#FF5722"),
                new CategoryData("Restaurants", "#FF9800"),
                new CategoryData("Transport", "#2196F3"),
                new CategoryData("Fuel", "#607D8B"),
                new CategoryData("Electronics", "#9C27B0"),
                new CategoryData("Fashion", "#E91E63"),
                new CategoryData("Health & Beauty", "#00BCD4"),
                new CategoryData("Home & Garden", "#8BC34A"),
                new CategoryData("Entertainment", "#673AB7"),
                new CategoryData("Pharmacy", "#F44336"),
                new CategoryData("Coffee & Bakery", "#795548"),
                new CategoryData("Sports", "#FF6F00"),
                new CategoryData("Books & Media", "#3F51B5"),
                new CategoryData("Online Shopping", "#00BCD4")
        );

        Map<String, ShopCategory> savedCategories = categoriesData.stream()
                .map(data -> ShopCategory.builder()
                        .name(data.name())
                        .color(data.color())
                        .build())
                .map(shopCategoryRepository::save)
                .collect(Collectors.toMap(ShopCategory::getName, c -> c));

        List<ShopData> shopsData = List.of(
                new ShopData("Biedronka", "Groceries", "/logos/biedronka.png"),
                new ShopData("Lidl", "Groceries", "/logos/lidl.png"),
                new ShopData("Kaufland", "Groceries", "/logos/kaufland.png"),
                new ShopData("Auchan", "Groceries", "/logos/auchan.png"),
                new ShopData("Carrefour", "Groceries", "/logos/carrefour.png"),
                new ShopData("Tesco", "Groceries", "/logos/tesco.png"),
                new ShopData("Żabka", "Groceries", "/logos/zabka.png"),
                new ShopData("Dino", "Groceries", "/logos/dino.png"),
                new ShopData("Netto", "Groceries", "/logos/netto.png"),
                new ShopData("Polomarket", "Groceries", "/logos/polomarket.png"),
                new ShopData("Stokrotka", "Groceries", "/logos/stokrotka.png"),
                new ShopData("Intermarche", "Groceries", "/logos/intermarche.png"),
                new ShopData("Lewiatan", "Groceries", "/logos/lewiatan.png"),
                new ShopData("Freshmarket", "Groceries", "/logos/freshmarket.png"),
                new ShopData("McDonald's", "Fast Food", "/logos/mcdonalds.png"),
                new ShopData("KFC", "Fast Food", "/logos/kfc.png"),
                new ShopData("Burger King", "Fast Food", "/logos/burgerking.png"),
                new ShopData("Subway", "Fast Food", "/logos/subway.png"),
                new ShopData("Pizza Hut", "Fast Food", "/logos/pizzahut.png"),
                new ShopData("Domino's Pizza", "Fast Food", "/logos/dominos.png"),
                new ShopData("North Fish", "Fast Food", "/logos/northfish.png"),
                new ShopData("Telepizza", "Fast Food", "/logos/telepizza.png"),
                new ShopData("Da Grasso", "Fast Food", "/logos/dagrasso.png"),
                new ShopData("Uber Eats", "Fast Food", "/logos/ubereats.png"),
                new ShopData("Bolt Food", "Fast Food", "/logos/boltfood.jpeg"),
                new ShopData("Glovo", "Fast Food", "/logos/glovo.png"),
                new ShopData("Wolt", "Fast Food", "/logos/wolt.png"),
                new ShopData("Pyszne.pl", "Fast Food", "/logos/pyszne.png"),
                new ShopData("Uber", "Transport", "/logos/uber.png"),
                new ShopData("Bolt", "Transport", "/logos/bolt.png"),
                new ShopData("Free Now", "Transport", "/logos/freenow.png"),
                new ShopData("Jakdojade", "Transport", "/logos/jakdojade.png"),
                new ShopData("PKP Intercity", "Transport", "/logos/pkp.png"),
                new ShopData("FlixBus", "Transport", "/logos/flixbus.png"),
                new ShopData("Blablacar", "Transport", "/logos/blablacar.png"),
                new ShopData("Orlen", "Fuel", "/logos/orlen.png"),
                new ShopData("Shell", "Fuel", "/logos/shell.png"),
                new ShopData("BP", "Fuel", "/logos/bp.png"),
                new ShopData("Circle K", "Fuel", "/logos/circlek.png"),
                new ShopData("Lotos", "Fuel", "/logos/lotos.png"),
                new ShopData("Media Markt", "Electronics", "/logos/mediamarkt.png"),
                new ShopData("Media Expert", "Electronics", "/logos/mediaexpert.png"),
                new ShopData("RTV Euro AGD", "Electronics", "/logos/rtveuroagd.png"),
                new ShopData("x-kom", "Electronics", "/logos/x-kom.png"),
                new ShopData("Komputronik", "Electronics", "/logos/komputronik.png"),
                new ShopData("Morele.net", "Electronics", "/logos/morele.png"),
                new ShopData("Zara", "Fashion", "/logos/zara.png"),
                new ShopData("H&M", "Fashion", "/logos/hm.png"),
                new ShopData("Reserved", "Fashion", "/logos/reserved.png"),
                new ShopData("Deichmann", "Fashion", "/logos/deichmann.png"),
                new ShopData("C&A", "Fashion", "/logos/ca.png"),
                new ShopData("Cropp", "Fashion", "/logos/cropp.png"),
                new ShopData("House", "Fashion", "/logos/house.png"),
                new ShopData("Sinsay", "Fashion", "/logos/sinsay.png"),
                new ShopData("Pepco", "Fashion", "/logos/pepco.png"),
                new ShopData("Nike", "Fashion", "/logos/nike.png"),
                new ShopData("Adidas", "Fashion", "/logos/adidas.png"),
                new ShopData("Rossmann", "Health & Beauty", "/logos/rossmann.png"),
                new ShopData("Hebe", "Health & Beauty", "/logos/hebe.png"),
                new ShopData("Super-Pharm", "Health & Beauty", "/logos/superpharm.png"),
                new ShopData("Sephora", "Health & Beauty", "/logos/sephora.png"),
                new ShopData("Douglas", "Health & Beauty", "/logos/douglas.png"),
                new ShopData("DOZ", "Pharmacy", "/logos/doz.png"),
                new ShopData("Gemini", "Pharmacy", "/logos/gemini.png"),
                new ShopData("Dbam o Zdrowie", "Pharmacy", "/logos/dbamodrowie.png"),
                new ShopData("IKEA", "Home & Garden", "/logos/ikea.png"),
                new ShopData("Castorama", "Home & Garden", "/logos/castorama.png"),
                new ShopData("Leroy Merlin", "Home & Garden", "/logos/leroymerlin.png"),
                new ShopData("OBI", "Home & Garden", "/logos/obi.png"),
                new ShopData("Jysk", "Home & Garden", "/logos/jysk.png"),
                new ShopData("Agata Meble", "Home & Garden", "/logos/agata.png"),
                new ShopData("Starbucks", "Coffee & Bakery", "/logos/starbucks.png"),
                new ShopData("Costa Coffee", "Coffee & Bakery", "/logos/costacoffee.png"),
                new ShopData("Cinema City", "Entertainment", "/logos/cinemacity.png"),
                new ShopData("Multikino", "Entertainment", "/logos/multikino.png"),
                new ShopData("Helios", "Entertainment", "/logos/helios.png"),
                new ShopData("Netflix", "Entertainment", "/logos/netflix.png"),
                new ShopData("Spotify", "Entertainment", "/logos/spotify.png"),
                new ShopData("HBO Max", "Entertainment", "/logos/hbomax.png"),
                new ShopData("Disney+", "Entertainment", "/logos/disneyplus.png"),
                new ShopData("YouTube Premium", "Entertainment", "/logos/youtube.png"),
                new ShopData("Empik", "Books & Media", "/logos/empik.png"),
                new ShopData("Allegro", "Online Shopping", "/logos/allegro.png"),
                new ShopData("OLX", "Online Shopping", "/logos/olx.png"),
                new ShopData("Vinted", "Online Shopping", "/logos/vinted.png"),
                new ShopData("Amazon", "Online Shopping", "/logos/amazon.png"),
                new ShopData("Zalando", "Online Shopping", "/logos/zalando.png"),
                new ShopData("AliExpress", "Online Shopping", "/logos/aliexpress.png"),
                new ShopData("Decathlon", "Sports", "/logos/decathlon.png"),
                new ShopData("Go Sport", "Sports", "/logos/gosport.png")
        );

        for (ShopData shopData : shopsData) {
            ShopCategory category = savedCategories.get(shopData.categoryName());

            if (category == null) {
                System.err.println("⚠️ Warning: Category not found for shop: " + shopData.name());
                continue;
            }

            if (!shopRepository.existsByName(shopData.name())) {
                Shop shop = Shop.builder()
                        .name(shopData.name())
                        .category(category)
                        .logoUrl(shopData.logo())
                        .build();
                shopRepository.save(shop);
            }
        }

        System.out.println("complete initalization");
    }
}