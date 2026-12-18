package com.example.delivery.service;

import com.example.delivery.model.Order;
import com.example.delivery.model.OrderItem;
import com.example.delivery.model.Product;
import com.example.delivery.model.RewardDish;
import com.example.delivery.model.UserAnalyticsSnapshot;
import com.example.delivery.repository.OrderRepository;
import com.example.delivery.repository.ProductRepository;
import com.example.delivery.repository.RewardDishRepository;
import com.example.delivery.repository.UserAnalyticsSnapshotRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
public class OrderAnalyticsService {

    private static final int ORDERS_LIMIT = 5;

    private final OrderRepository orderRepository;
    private final ProductRepository productRepository;
    private final RewardDishRepository rewardDishRepository;
    private final UserAnalyticsSnapshotRepository snapshotRepository;

    public OrderAnalyticsService(
            OrderRepository orderRepository,
            ProductRepository productRepository,
            RewardDishRepository rewardDishRepository,
            UserAnalyticsSnapshotRepository snapshotRepository
    ) {
        this.orderRepository = orderRepository;
        this.productRepository = productRepository;
        this.rewardDishRepository = rewardDishRepository;
        this.snapshotRepository = snapshotRepository;
    }

    @Transactional
    @SuppressWarnings({"rawtypes", "unchecked"})
    public Map<String, Object> createAndSaveSnapshotWithBreakdown(String username) {
        List allOrders = orderRepository.findByUsernameOrderByIdDesc(username);
        ArrayList recentOrders = new ArrayList();
        for (int i = 0; i < allOrders.size() && i < ORDERS_LIMIT; i++) {
            Order o = (Order) allOrders.get(i);
            o.getItems().size();
            recentOrders.add(o);
        }

        HashMap dishToCuisine = new HashMap();
        List allProducts = productRepository.findAll();
        for (int i = 0; i < allProducts.size(); i++) {
            Product product = (Product) allProducts.get(i);
            if (product.getName() != null) {
                String cuisine = (product.getCategory() != null && product.getCategory().getName() != null)
                        ? product.getCategory().getName()
                        : "Інша кухня";
                String key = product.getName().trim().toLowerCase(Locale.ROOT);
                if (!dishToCuisine.containsKey(key)) {
                    dishToCuisine.put(key, cuisine);
                }
            }
        }

        List allRewards = rewardDishRepository.findAll();
        for (int i = 0; i < allRewards.size(); i++) {
            RewardDish rewardDish = (RewardDish) allRewards.get(i);
            if (rewardDish.getName() != null && rewardDish.getCuisineName() != null) {
                String key = rewardDish.getName().trim().toLowerCase(Locale.ROOT);
                if (!dishToCuisine.containsKey(key)) {
                    dishToCuisine.put(key, rewardDish.getCuisineName().trim());
                }
            }
        }

        LinkedHashMap dishWithCuisineCounts = new LinkedHashMap();
        LinkedHashMap cuisineCounts = new LinkedHashMap();
        double totalSpent = 0.0;

        for (int i = 0; i < recentOrders.size(); i++) {
            Order order = (Order) recentOrders.get(i);
            if (order.getTotalPrice() != null) {
                totalSpent += order.getTotalPrice();
            }
            if (order.getItems() == null) {
                continue;
            }
            for (OrderItem item : order.getItems()) {
                int qty = (item.getQuantity() != null && item.getQuantity() > 0) ? item.getQuantity() : 1;
                String rawName = item.getProductName() != null ? item.getProductName().trim() : "Страва";
                boolean isRewardItem = rawName.contains("[за ");
                String cleanDishName = rawName.replaceAll("\\s*\\[за \\d+ балів]\\s*$", "").trim();
                if (cleanDishName.isEmpty()) {
                    cleanDishName = rawName;
                }

                String lookupKey = cleanDishName.toLowerCase(Locale.ROOT);
                String cuisine = dishToCuisine.containsKey(lookupKey)
                        ? (String) dishToCuisine.get(lookupKey)
                        : (isRewardItem ? "Бонусні страви" : "Інша кухня");

                String cuisineTag = isRewardItem
                        ? ("Бонусні страви".equals(cuisine) ? "за бали" : cuisine + ", за бали")
                        : cuisine;

                String dishLabel = cleanDishName + " (" + cuisineTag + ")";
                int prevDishQty = dishWithCuisineCounts.containsKey(dishLabel)
                        ? ((Integer) dishWithCuisineCounts.get(dishLabel)).intValue()
                        : 0;
                dishWithCuisineCounts.put(dishLabel, prevDishQty + qty);

                int prevCuisineQty = cuisineCounts.containsKey(cuisine)
                        ? ((Integer) cuisineCounts.get(cuisine)).intValue()
                        : 0;
                cuisineCounts.put(cuisine, prevCuisineQty + qty);
            }
        }

        ArrayList sortedDishes = new ArrayList(dishWithCuisineCounts.entrySet());
        sortedDishes.sort((a, b) -> Integer.compare(
                ((Integer) ((Map.Entry) b).getValue()).intValue(),
                ((Integer) ((Map.Entry) a).getValue()).intValue()
        ));

        ArrayList sortedCuisines = new ArrayList(cuisineCounts.entrySet());
        sortedCuisines.sort((a, b) -> Integer.compare(
                ((Integer) ((Map.Entry) b).getValue()).intValue(),
                ((Integer) ((Map.Entry) a).getValue()).intValue()
        ));

        String topDishesSummary;
        if (sortedDishes.isEmpty()) {
            topDishesSummary = "Немає даних про страви за останні замовлення.";
        } else {
            ArrayList dishParts = new ArrayList();
            for (int i = 0; i < sortedDishes.size() && i < 5; i++) {
                Map.Entry e = (Map.Entry) sortedDishes.get(i);
                dishParts.add(e.getKey() + " — " + e.getValue() + " шт.");
            }
            topDishesSummary = String.join("; ", dishParts);
        }

        String topCuisinesSummary;
        if (sortedCuisines.isEmpty()) {
            topCuisinesSummary = "Немає даних про кухні.";
        } else {
            ArrayList cuisineParts = new ArrayList();
            for (int i = 0; i < sortedCuisines.size(); i++) {
                Map.Entry e = (Map.Entry) sortedCuisines.get(i);
                cuisineParts.add(e.getKey() + " — " + e.getValue() + " шт.");
            }
            topCuisinesSummary = String.join("; ", cuisineParts);
        }

        int ordersAnalyzed = recentOrders.size();
        Optional<UserAnalyticsSnapshot> latestOpt = snapshotRepository.findFirstByUsernameOrderByIdDesc(username);

        boolean duplicate = false;
        UserAnalyticsSnapshot saved;
        if (latestOpt.isPresent() && isSameSnapshot(latestOpt.get(), ordersAnalyzed, totalSpent, topDishesSummary, topCuisinesSummary)) {
            saved = latestOpt.get();
            duplicate = true;
        } else {
            UserAnalyticsSnapshot snapshot = new UserAnalyticsSnapshot();
            snapshot.setUsername(username);
            snapshot.setOrdersAnalyzed(ordersAnalyzed);
            snapshot.setTopDishesSummary(topDishesSummary);
            snapshot.setTopCuisinesSummary(topCuisinesSummary);
            snapshot.setTotalSpent(totalSpent);
            saved = snapshotRepository.save(snapshot);
        }

        ArrayList dishItems = toChartItems(sortedDishes);
        ArrayList cuisineItems = toChartItems(sortedCuisines);

        Map<String, Object> result = new HashMap<>();
        result.put("snapshot", saved);
        result.put("duplicate", duplicate);
        result.put("dishItems", dishItems);
        result.put("cuisineItems", cuisineItems);
        return result;
    }

    private boolean isSameSnapshot(
            UserAnalyticsSnapshot latest,
            int ordersAnalyzed,
            double totalSpent,
            String topDishesSummary,
            String topCuisinesSummary
    ) {
        double latestSpent = latest.getTotalSpent() != null ? latest.getTotalSpent() : 0.0;
        return latest.getOrdersAnalyzed() == ordersAnalyzed
                && Math.abs(latestSpent - totalSpent) < 0.001
                && Objects.equals(latest.getTopDishesSummary(), topDishesSummary)
                && Objects.equals(latest.getTopCuisinesSummary(), topCuisinesSummary);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private ArrayList toChartItems(ArrayList entries) {
        int totalQty = 0;
        for (int i = 0; i < entries.size(); i++) {
            Map.Entry entry = (Map.Entry) entries.get(i);
            totalQty += ((Integer) entry.getValue()).intValue();
        }

        ArrayList list = new ArrayList();
        for (int i = 0; i < entries.size(); i++) {
            Map.Entry entry = (Map.Entry) entries.get(i);
            int count = ((Integer) entry.getValue()).intValue();
            HashMap row = new HashMap();
            row.put("label", entry.getKey());
            row.put("count", count);
            double pct = totalQty > 0 ? (count * 100.0 / totalQty) : 0.0;
            row.put("percent", Math.round(pct * 10.0) / 10.0);
            list.add(row);
        }
        return list;
    }

    @Transactional(readOnly = true)
    @SuppressWarnings("rawtypes")
    public List getSavedSnapshots(String username) {
        return snapshotRepository.findTop10ByUsernameOrderByCreatedAtDesc(username);
    }
}