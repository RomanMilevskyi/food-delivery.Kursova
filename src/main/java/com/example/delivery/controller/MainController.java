package com.example.delivery.controller;

import com.example.delivery.model.Order;
import com.example.delivery.model.OrderItem;
import com.example.delivery.model.RewardDish;
import com.example.delivery.model.User;
import com.example.delivery.model.UserAnalyticsSnapshot;
import com.example.delivery.repository.OrderRepository;
import com.example.delivery.repository.ProductRepository;
import com.example.delivery.repository.RewardDishRepository;
import com.example.delivery.service.OrderAnalyticsService;
import com.example.delivery.service.UserService;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@Controller
public class MainController {
    private static final double MIN_REGULAR_SUBTOTAL_FOR_REWARD = 200.0;

    private final UserService userService;
    private final ProductRepository productRepository;
    private final OrderRepository orderRepository;
    private final RewardDishRepository rewardDishRepository;
    private final OrderAnalyticsService orderAnalyticsService;

    public MainController(
            UserService userService,
            ProductRepository productRepository,
            OrderRepository orderRepository,
            RewardDishRepository rewardDishRepository,
            OrderAnalyticsService orderAnalyticsService
    ) {
        this.userService = userService;
        this.productRepository = productRepository;
        this.orderRepository = orderRepository;
        this.rewardDishRepository = rewardDishRepository;
        this.orderAnalyticsService = orderAnalyticsService;
    }

    @GetMapping("/")
    @Transactional(readOnly = true)
    public String index(
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) String dishType,
            @RequestParam(required = false) Boolean rewards,
            HttpSession session,
            Model model
    ) {
        String username = (String) session.getAttribute("loggedInUser");
        model.addAttribute("username", username);
        model.addAttribute("isAdmin", username != null && userService.isAdmin(username));

        boolean rewardsSelected = Boolean.TRUE.equals(rewards) && categoryId == null;
        model.addAttribute("rewardsSelected", rewardsSelected);

        if (username != null) {
            User currentUser = userService.findByUsername(username);
            model.addAttribute("currentUser", currentUser);
            model.addAttribute("loyaltyPoints", currentUser != null ? currentUser.getLoyaltyPoints() : 0);

            List<Order> allOrders = orderRepository.findByUsernameOrderByIdDesc(username);
            for (Order order : allOrders) {
                order.getItems().size();
            }

            List<Order> active = new ArrayList<>();
            List<Order> old = new ArrayList<>();
            for (Order order : allOrders) {
                if ("Виконано".equals(order.getStatus()) || "Відхилено".equals(order.getStatus())) {
                    old.add(order);
                } else {
                    active.add(order);
                }
            }

            model.addAttribute("activeOrders", active);
            model.addAttribute("oldOrders", old);
            model.addAttribute("analyticsSnapshots", orderAnalyticsService.getSavedSnapshots(username));
        } else {
            model.addAttribute("loyaltyPoints", 0);
            model.addAttribute("analyticsSnapshots", Collections.emptyList());
        }

        if (rewardsSelected) {
            model.addAttribute("rewardDishes", rewardDishRepository.findAllByOrderByIdAsc());
            model.addAttribute("products", Collections.emptyList());
            model.addAttribute("selectedCategoryId", null);
            model.addAttribute("selectedDishType", null);
            return "index";
        }

        model.addAttribute("rewardDishes", Collections.emptyList());

        String normalizedDishType = (dishType != null && !dishType.isBlank() && !"Усі".equalsIgnoreCase(dishType))
                ? dishType.trim()
                : null;

        if (categoryId != null) {
            if (normalizedDishType != null) {
                model.addAttribute("products", productRepository.findByCategoryIdAndDishType(categoryId, normalizedDishType));
            } else {
                model.addAttribute("products", productRepository.findByCategoryId(categoryId));
            }
        } else {
            normalizedDishType = null;
            model.addAttribute("products", productRepository.findAll());
        }

        model.addAttribute("selectedCategoryId", categoryId);
        model.addAttribute("selectedDishType", normalizedDishType);
        return "index";
    }

    @PostMapping("/analytics/generate")
    @ResponseBody
    @Transactional
    public Map<String, Object> generateAnalytics(HttpSession session) {
        Map<String, Object> resp = new HashMap<>();
        String username = (String) session.getAttribute("loggedInUser");
        if (username == null) {
            resp.put("ok", false);
            resp.put("message", "Необхідно увійти в акаунт.");
            return resp;
        }

        Map<String, Object> generated = orderAnalyticsService.createAndSaveSnapshotWithBreakdown(username);
        UserAnalyticsSnapshot snapshot = (UserAnalyticsSnapshot) generated.get("snapshot");

        resp.put("ok", true);
        resp.put("duplicate", Boolean.TRUE.equals(generated.get("duplicate")));
        resp.put("id", snapshot.getId());
        resp.put("ordersAnalyzed", snapshot.getOrdersAnalyzed());
        resp.put("topDishesSummary", snapshot.getTopDishesSummary());
        resp.put("topCuisinesSummary", snapshot.getTopCuisinesSummary());
        resp.put("totalSpent", snapshot.getTotalSpent());
        resp.put("dishItems", generated.get("dishItems"));
        resp.put("cuisineItems", generated.get("cuisineItems"));
        resp.put("createdAt", snapshot.getCreatedAt() != null ? snapshot.getCreatedAt().toString() : "");
        return resp;
    }

    @PostMapping("/update-profile")
    @ResponseBody
    @Transactional
    public Map<String, Object> updateProfile(
            @RequestParam(required = false) String fullName,
            @RequestParam(required = false) String phone,
            @RequestParam(required = false) String email,
            HttpSession session
    ) {
        Map<String, Object> resp = new HashMap<>();
        String username = (String) session.getAttribute("loggedInUser");
        if (username == null) {
            resp.put("ok", false);
            resp.put("message", "Необхідно увійти в акаунт.");
            return resp;
        }

        boolean saved = userService.updateProfile(username, fullName, phone, email);
        resp.put("ok", saved);
        resp.put("message", saved ? "Дані профілю збережено!" : "Не вдалося зберегти дані.");
        return resp;
    }

    @PostMapping("/update-order-status")
    @ResponseBody
    @Transactional
    public Map<String, Object> updateStatus(
            @RequestParam Long orderId,
            @RequestParam String status,
            @RequestParam(required = false) String comment,
            HttpSession session
    ) {
        Map<String, Object> resp = new HashMap<>();
        String username = (String) session.getAttribute("loggedInUser");
        if (username == null) {
            resp.put("ok", false);
            resp.put("message", "Необхідно увійти в акаунт.");
            return resp;
        }

        Order order = orderRepository.findById(orderId).orElse(null);
        if (order == null || !username.equals(order.getUsername())) {
            resp.put("ok", false);
            resp.put("message", "Замовлення не знайдено.");
            return resp;
        }

        if ("Відхилено".equals(status)) {
            if (comment == null || comment.trim().isEmpty()) {
                resp.put("ok", false);
                resp.put("message", "Для відхилення замовлення обов'язково вкажіть причину.");
                return resp;
            }
            order.setStatus("Відхилено");
            order.setUserComment(comment.trim());
            order.setAdminReviewed(false);
            orderRepository.save(order);
            resp.put("ok", true);
            resp.put("message", "Замовлення відхилено. Причину передано адміністратору.");
            return resp;
        }

        if ("Виконано".equals(status)) {
            if (comment != null && !comment.trim().isEmpty()) {
                order.setUserComment(comment.trim());
            }
            boolean alreadyCompleted = "Виконано".equals(order.getStatus());
            order.setStatus("Виконано");
            orderRepository.save(order);

            if (!alreadyCompleted) {
                double regularSubtotal = calculateRegularSubtotal(order);
                userService.addPointsForOrderTotal(username, regularSubtotal);
            }

            User updatedUser = userService.findByUsername(username);
            resp.put("ok", true);
            resp.put("loyaltyPoints", updatedUser != null ? updatedUser.getLoyaltyPoints() : 0);
            resp.put("message", "Отримання замовлення підтверджено!");
            return resp;
        }

        order.setStatus(status);
        orderRepository.save(order);
        resp.put("ok", true);
        resp.put("message", "Статус оновлено.");
        return resp;
    }

    private double calculateRegularSubtotal(Order order) {
        double subtotal = 0.0;
        if (order.getItems() != null) {
            for (OrderItem item : order.getItems()) {
                double unitPrice = item.getUnitPrice() != null ? item.getUnitPrice() : 0.0;
                int qty = item.getQuantity() != null ? item.getQuantity() : 1;
                if (unitPrice > 0.0) {
                    subtotal += unitPrice * qty;
                }
            }
        }
        if (subtotal <= 0.0 && order.getTotalPrice() != null && order.getTotalPrice() > 0.0) {
            subtotal = order.getTotalPrice();
        }
        return subtotal;
    }

    @GetMapping("/admin")
    @Transactional(readOnly = true)
    public String adminPage(
            @RequestParam(required = false, defaultValue = "rejected") String filter,
            HttpSession session,
            Model model
    ) {
        String username = (String) session.getAttribute("loggedInUser");
        if (username == null) {
            return "redirect:/login";
        }
        if (!userService.isAdmin(username)) {
            return "redirect:/";
        }

        List<Order> allOrders = orderRepository.findAllByOrderByIdDesc();
        List<Order> filteredOrders = new ArrayList<>();
        int rejectedCount = 0;
        int unreviewedRejectedCount = 0;
        int commentedCount = 0;

        for (Order order : allOrders) {
            order.getItems().size();
            boolean isRejected = "Відхилено".equals(order.getStatus());
            boolean hasComment = order.getUserComment() != null && !order.getUserComment().trim().isEmpty();

            if (isRejected) {
                rejectedCount++;
                if (!order.isAdminReviewed()) {
                    unreviewedRejectedCount++;
                }
            }
            if (hasComment) {
                commentedCount++;
            }

            if ("rejected".equals(filter) && isRejected) {
                filteredOrders.add(order);
            } else if ("unreviewed".equals(filter) && isRejected && !order.isAdminReviewed()) {
                filteredOrders.add(order);
            } else if ("comments".equals(filter) && hasComment) {
                filteredOrders.add(order);
            } else if ("all".equals(filter)) {
                filteredOrders.add(order);
            }
        }

        model.addAttribute("username", username);
        model.addAttribute("filter", filter);
        model.addAttribute("orders", filteredOrders);
        model.addAttribute("totalOrdersCount", allOrders.size());
        model.addAttribute("rejectedCount", rejectedCount);
        model.addAttribute("unreviewedRejectedCount", unreviewedRejectedCount);
        model.addAttribute("commentedCount", commentedCount);
        return "admin";
    }

    @PostMapping("/admin/orders/{orderId}/resolve")
    @Transactional
    public String resolveOrder(
            @PathVariable Long orderId,
            @RequestParam(required = false) String adminComment,
            @RequestParam(required = false, defaultValue = "0") int compensationPoints,
            @RequestParam(required = false, defaultValue = "false") boolean refundSpentPoints,
            @RequestParam(required = false, defaultValue = "rejected") String filter,
            HttpSession session
    ) {
        String username = (String) session.getAttribute("loggedInUser");
        if (username == null || !userService.isAdmin(username)) {
            return "redirect:/login";
        }

        Order order = orderRepository.findById(orderId).orElse(null);
        if (order != null) {
            int pointsToGrant = Math.max(0, compensationPoints);
            if (refundSpentPoints && order.getSpentPoints() > 0) {
                pointsToGrant += order.getSpentPoints();
                order.setSpentPoints(0);
            }

            if (pointsToGrant > 0 && order.getUsername() != null) {
                userService.grantCompensationPoints(order.getUsername(), pointsToGrant);
                order.setCompensatedPoints(order.getCompensatedPoints() + pointsToGrant);
            }

            String trimmedComment = adminComment != null ? adminComment.trim() : "";
            if (!trimmedComment.isEmpty()) {
                order.setAdminComment(trimmedComment);
            } else if (order.getAdminComment() == null || order.getAdminComment().isBlank()) {
                order.setAdminComment("Розглянуто адміністратором.");
            }

            order.setAdminReviewed(true);
            orderRepository.save(order);
        }

        return "redirect:/admin?filter=" + filter + "&updated=true";
    }

    @PostMapping("/add-to-cart")
    @ResponseBody
    @SuppressWarnings({"rawtypes", "unchecked"})
    public Map<String, Object> addToCart(
            @RequestParam String name,
            @RequestParam(required = false, defaultValue = "0.0") Double price,
            @RequestParam(required = false, defaultValue = "false") boolean reward,
            @RequestParam(required = false) Long rewardDishId,
            HttpSession session
    ) {
        Map<String, Object> resp = new HashMap<>();
        String username = (String) session.getAttribute("loggedInUser");

        String itemName = name;
        double itemPrice = price != null ? price : 0.0;
        int pointsCost = 0;

        if (reward) {
            RewardDish dish = rewardDishId != null
                    ? rewardDishRepository.findById(rewardDishId).orElse(null)
                    : null;
            if (dish == null) {
                resp.put("ok", false);
                resp.put("message", "Страву за бали не знайдено.");
                return resp;
            }

            if (username != null) {
                User user = userService.findByUsername(username);
                int availablePoints = user != null ? user.getLoyaltyPoints() : 0;

                List cart = (List) session.getAttribute("cart");
                int reservedPointsInCart = 0;
                if (cart != null) {
                    for (Object obj : cart) {
                        Map existing = (Map) obj;
                        if (Boolean.TRUE.equals(existing.get("reward"))) {
                            int pCost = existing.get("pointsCost") != null ? ((Number) existing.get("pointsCost")).intValue() : 0;
                            int qty = existing.get("quantity") != null ? ((Number) existing.get("quantity")).intValue() : 1;
                            reservedPointsInCart += pCost * qty;
                        }
                    }
                }

                if (availablePoints < reservedPointsInCart + dish.getPointsCost()) {
                    resp.put("ok", false);
                    resp.put("message", "Недостатньо балів для додавання цієї страви (доступно: "
                            + Math.max(0, availablePoints - reservedPointsInCart) + " балів).");
                    return resp;
                }
            }

            itemName = dish.getName();
            itemPrice = 0.0;
            pointsCost = dish.getPointsCost();
        }

        List cart = (List) session.getAttribute("cart");
        if (cart == null) {
            cart = new ArrayList();
        }

        boolean found = false;
        for (Object obj : cart) {
            Map existing = (Map) obj;
            boolean existingReward = Boolean.TRUE.equals(existing.get("reward"));
            double existingPrice = existing.get("price") != null ? ((Number) existing.get("price")).doubleValue() : 0.0;
            if (existingReward == reward
                    && itemName.equals(existing.get("name"))
                    && Double.compare(existingPrice, itemPrice) == 0) {
                Object qtyObj = existing.get("quantity");
                int currentQty = qtyObj != null ? ((Number) qtyObj).intValue() : 1;
                existing.put("quantity", currentQty + 1);
                found = true;
                break;
            }
        }

        if (!found) {
            Map item = new HashMap();
            item.put("name", itemName);
            item.put("price", itemPrice);
            item.put("quantity", 1);
            item.put("reward", reward);
            item.put("pointsCost", pointsCost);
            cart.add(item);
        }

        session.setAttribute("cart", cart);
        resp.put("ok", true);
        if (reward && username == null) {
            resp.put("message", itemName + " (" + pointsCost + " балів) додано в кошик! Для оформлення увійдіть у акаунт.");
        } else {
            resp.put("message", reward
                    ? itemName + " (" + pointsCost + " балів) додано в кошик!"
                    : itemName + " додано!");
        }
        return resp;
    }

    @PostMapping("/cart/update")
    @ResponseBody
    @SuppressWarnings({"rawtypes", "unchecked"})
    public Map<String, Object> updateCartItemQuantity(
            @RequestParam int index,
            @RequestParam int delta,
            HttpSession session
    ) {
        Map<String, Object> resp = new HashMap<>();
        List cart = (List) session.getAttribute("cart");
        if (cart == null || index < 0 || index >= cart.size()) {
            resp.put("ok", false);
            return resp;
        }

        Map item = (Map) cart.get(index);
        int currentQty = item.get("quantity") != null ? ((Number) item.get("quantity")).intValue() : 1;
        int newQty = currentQty + delta;

        if (newQty <= 0) {
            cart.remove(index);
        } else {
            if (delta > 0 && Boolean.TRUE.equals(item.get("reward"))) {
                String username = (String) session.getAttribute("loggedInUser");
                if (username != null) {
                    User user = userService.findByUsername(username);
                    int availablePoints = user != null ? user.getLoyaltyPoints() : 0;
                    int pCost = item.get("pointsCost") != null ? ((Number) item.get("pointsCost")).intValue() : 0;

                    int totalReserved = 0;
                    for (Object obj : cart) {
                        Map existing = (Map) obj;
                        if (Boolean.TRUE.equals(existing.get("reward"))) {
                            int c = existing.get("pointsCost") != null ? ((Number) existing.get("pointsCost")).intValue() : 0;
                            int q = existing.get("quantity") != null ? ((Number) existing.get("quantity")).intValue() : 1;
                            totalReserved += c * q;
                        }
                    }

                    if (availablePoints < totalReserved + pCost) {
                        resp.put("ok", false);
                        resp.put("message", "Недостатньо балів на балансі для збільшення кількості цієї страви.");
                        return resp;
                    }
                }
            }
            item.put("quantity", newQty);
        }

        session.setAttribute("cart", cart);
        resp.put("ok", true);
        return resp;
    }

    @PostMapping("/cart/remove")
    @ResponseBody
    @SuppressWarnings("rawtypes")
    public Map<String, Object> removeCartItem(@RequestParam int index, HttpSession session) {
        Map<String, Object> resp = new HashMap<>();
        List cart = (List) session.getAttribute("cart");
        if (cart != null && index >= 0 && index < cart.size()) {
            cart.remove(index);
            session.setAttribute("cart", cart);
        }
        resp.put("ok", true);
        return resp;
    }

    @GetMapping("/cart")
    @SuppressWarnings("rawtypes")
    public String viewCart(
            @RequestParam(required = false) Boolean authRequired,
            @RequestParam(required = false) Boolean rewardConditionFailed,
            @RequestParam(required = false) String rewardError,
            HttpSession session,
            Model model
    ) {
        List cart = (List) session.getAttribute("cart");
        if (cart == null) {
            cart = new ArrayList();
        }
        model.addAttribute("cart", cart);

        double total = 0;
        double regularSubtotal = 0;
        int totalRewardPoints = 0;
        boolean hasRewardItems = false;

        for (Object obj : cart) {
            Map item = (Map) obj;
            double itemPrice = item.get("price") != null ? ((Number) item.get("price")).doubleValue() : 0.0;
            Object qtyObj = item.get("quantity");
            int qty = qtyObj != null ? ((Number) qtyObj).intValue() : 1;
            boolean isReward = Boolean.TRUE.equals(item.get("reward"));
            int pCost = item.get("pointsCost") != null ? ((Number) item.get("pointsCost")).intValue() : 0;

            double lineTotal = itemPrice * qty;
            total += lineTotal;

            if (isReward) {
                hasRewardItems = true;
                totalRewardPoints += pCost * qty;
            } else {
                regularSubtotal += lineTotal;
            }
        }

        boolean rewardConditionMet = !hasRewardItems || regularSubtotal >= MIN_REGULAR_SUBTOTAL_FOR_REWARD;

        String username = (String) session.getAttribute("loggedInUser");
        User currentUser = username != null ? userService.findByUsername(username) : null;

        model.addAttribute("total", total);
        model.addAttribute("regularSubtotal", regularSubtotal);
        model.addAttribute("totalRewardPoints", totalRewardPoints);
        model.addAttribute("hasRewardItems", hasRewardItems);
        model.addAttribute("rewardConditionMet", rewardConditionMet);
        model.addAttribute("minRegularForReward", MIN_REGULAR_SUBTOTAL_FOR_REWARD);
        model.addAttribute("loyaltyPoints", currentUser != null ? currentUser.getLoyaltyPoints() : 0);
        model.addAttribute("username", username);
        model.addAttribute("authRequired", Boolean.TRUE.equals(authRequired));
        model.addAttribute("rewardConditionFailed", Boolean.TRUE.equals(rewardConditionFailed));
        model.addAttribute("rewardError", rewardError);
        return "cart";
    }

    @PostMapping("/checkout")
    @Transactional
    @SuppressWarnings("rawtypes")
    public String checkout(
            @RequestParam String address,
            @RequestParam(required = false) Double latitude,
            @RequestParam(required = false) Double longitude,
            @RequestParam String paymentMethod,
            HttpSession session
    ) {
        String username = (String) session.getAttribute("loggedInUser");
        if (username == null) {
            return "redirect:/cart?authRequired=true";
        }

        List cart = (List) session.getAttribute("cart");
        if (cart != null && !cart.isEmpty()) {
            double total = 0;
            double regularSubtotal = 0;
            int totalRewardPoints = 0;
            boolean hasRewardItems = false;

            for (Object obj : cart) {
                Map item = (Map) obj;
                double itemPrice = item.get("price") != null ? ((Number) item.get("price")).doubleValue() : 0.0;
                Object qtyObj = item.get("quantity");
                int qty = qtyObj != null ? ((Number) qtyObj).intValue() : 1;
                boolean isReward = Boolean.TRUE.equals(item.get("reward"));
                int pCost = item.get("pointsCost") != null ? ((Number) item.get("pointsCost")).intValue() : 0;

                double lineTotal = itemPrice * qty;
                total += lineTotal;
                if (isReward) {
                    hasRewardItems = true;
                    totalRewardPoints += pCost * qty;
                } else {
                    regularSubtotal += lineTotal;
                }
            }

            if (hasRewardItems && regularSubtotal < MIN_REGULAR_SUBTOTAL_FOR_REWARD) {
                return "redirect:/cart?rewardConditionFailed=true";
            }

            if (totalRewardPoints > 0 && !userService.spendPoints(username, totalRewardPoints)) {
                return "redirect:/cart?rewardConditionFailed=true&rewardError=insufficient_points";
            }

            Order order = new Order();
            order.setUsername(username);
            order.setAddress(address);
            order.setLatitude(latitude);
            order.setLongitude(longitude);
            order.setPaymentMethod(totalRewardPoints > 0 ? paymentMethod + " + " + totalRewardPoints + " балів" : paymentMethod);
            order.setStatus("Готується");
            order.setSpentPoints(totalRewardPoints);
            order.setCompensatedPoints(0);
            order.setAdminReviewed(false);

            for (Object obj : cart) {
                Map item = (Map) obj;
                String baseItemName = (String) item.get("name");
                double itemPrice = item.get("price") != null ? ((Number) item.get("price")).doubleValue() : 0.0;
                Object qtyObj = item.get("quantity");
                int qty = qtyObj != null ? ((Number) qtyObj).intValue() : 1;
                boolean isReward = Boolean.TRUE.equals(item.get("reward"));
                int pCost = item.get("pointsCost") != null ? ((Number) item.get("pointsCost")).intValue() : 0;

                String orderItemName = isReward ? baseItemName + " [за " + (pCost * qty) + " балів]" : baseItemName;
                OrderItem orderItem = new OrderItem(null, orderItemName, itemPrice, qty);
                order.addItem(orderItem);
            }

            order.setTotalPrice(total);
            orderRepository.save(order);
            session.removeAttribute("cart");
        }
        return "redirect:/?ordered=true";
    }

    @GetMapping("/login")
    public String loginPage() {
        return "login";
    }

    @PostMapping("/login")
    public String login(@RequestParam String username, @RequestParam String password, HttpSession session, Model model) {
        if (userService.authenticate(username, password)) {
            session.setAttribute("loggedInUser", username);
            if (userService.isAdmin(username)) {
                return "redirect:/admin";
            }
            return "redirect:/";
        }
        model.addAttribute("error", "Помилка");
        return "login";
    }

    @GetMapping("/register")
    public String registerPage() {
        return "register";
    }

    @PostMapping("/register")
    public String register(@RequestParam String username, @RequestParam String password) {
        userService.saveUser(username, password);
        return "redirect:/login";
    }

    @GetMapping("/logout")
    public String logout(HttpSession session) {
        session.invalidate();
        return "redirect:/";
    }
}