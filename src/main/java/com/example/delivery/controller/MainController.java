package com.example.delivery.controller;

import com.example.delivery.model.Order;
import com.example.delivery.repository.OrderRepository;
import com.example.delivery.repository.ProductRepository;
import com.example.delivery.service.UserService;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import java.util.*;
import java.util.stream.Collectors;

@Controller
public class MainController {
    private final UserService userService;
    private final ProductRepository productRepository;
    private final OrderRepository orderRepository;

    public MainController(UserService userService, ProductRepository productRepository, OrderRepository orderRepository) {
        this.userService = userService;
        this.productRepository = productRepository;
        this.orderRepository = orderRepository;
    }

    @GetMapping("/")
    public String index(@RequestParam(required = false) Long categoryId, HttpSession session, Model model) {
        String username = (String) session.getAttribute("loggedInUser");
        model.addAttribute("username", username);
        
        if (username != null) {
            List<Order> allOrders = orderRepository.findByUsernameOrderByCreatedAtDesc(username);
            // Нові замовлення (ті, що готуються, в дорозі або доставлені, але ще не закриті)
            model.addAttribute("activeOrders", allOrders.stream()
                .filter(o -> !o.getStatus().equals("Виконано") && !o.getStatus().equals("Відхилено"))
                .collect(Collectors.toList()));
            // Історія (старі замовлення)
            model.addAttribute("oldOrders", allOrders.stream()
                .filter(o -> o.getStatus().equals("Виконано") || o.getStatus().equals("Відхилено"))
                .collect(Collectors.toList()));
        }
        
        model.addAttribute("products", categoryId != null ? productRepository.findByCategoryId(categoryId) : productRepository.findAll());
        return "index";
    }

    @PostMapping("/update-order-status")
    @ResponseBody
    public String updateStatus(@RequestParam Integer orderId, @RequestParam String status) {
        Order order = orderRepository.findById(orderId).orElse(null);
        if (order != null) {
            order.setStatus(status);
            orderRepository.save(order);
            return "OK";
        }
        return "Error";
    }

    @PostMapping("/add-to-cart")
    @ResponseBody
    public String addToCart(@RequestParam String name, @RequestParam Double price, HttpSession session) {
        List<Map<String, Object>> cart = (List<Map<String, Object>>) session.getAttribute("cart");
        if (cart == null) cart = new ArrayList<>();
        Map<String, Object> item = new HashMap<>();
        item.put("name", name); item.put("price", price);
        cart.add(item);
        session.setAttribute("cart", cart);
        return "Додано";
    }

    @GetMapping("/cart")
    public String viewCart(HttpSession session, Model model) {
        List<Map<String, Object>> cart = (List<Map<String, Object>>) session.getAttribute("cart");
        model.addAttribute("cart", cart == null ? new ArrayList<>() : cart);
        double total = 0;
        if (cart != null) for (Map<String, Object> item : cart) total += (Double) item.get("price");
        model.addAttribute("total", total);
        model.addAttribute("username", session.getAttribute("loggedInUser"));
        return "cart";
    }

    @PostMapping("/checkout")
    public String checkout(@RequestParam String address, @RequestParam String paymentMethod, HttpSession session) {
        String username = (String) session.getAttribute("loggedInUser");
        List<Map<String, Object>> cart = (List<Map<String, Object>>) session.getAttribute("cart");
        if (cart != null && !cart.isEmpty() && username != null) {
            double total = 0;
            for (Map<String, Object> item : cart) total += (Double) item.get("price");
            Order order = new Order();
            order.setUsername(username);
            order.setAddress(address);
            order.setPaymentMethod(paymentMethod);
            order.setTotalPrice(total);
            order.setStatus("Готується");
            orderRepository.save(order);
            session.removeAttribute("cart");
        }
        return "redirect:/?ordered=true";
    }

    @GetMapping("/login") public String loginPage() { return "login"; }
    @PostMapping("/login") public String login(@RequestParam String username, @RequestParam String password, HttpSession session, Model model) {
        if (userService.authenticate(username, password)) { session.setAttribute("loggedInUser", username); return "redirect:/"; }
        model.addAttribute("error", "Помилка"); return "login";
    }
    @GetMapping("/register") public String registerPage() { return "register"; }
    @PostMapping("/register") public String register(@RequestParam String username, @RequestParam String password) {
        userService.saveUser(username, password); return "redirect:/login";
    }
    @GetMapping("/logout") public String logout(HttpSession session) { session.invalidate(); return "redirect:/"; }
}