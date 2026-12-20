/*
 * BlueStar - Men's fashion store
 * Java Swing  |  CSV storage (no database, no libraries)
 *
 * Run:        javac BlueStar.java && java BlueStar
 *        or:  java BlueStar.java
 * Phone size: java BlueStar phone      (or just resize the window narrow)
 *
 * All data lives in ./bluestar_data/*.csv  (created automatically).
 * Demo account:  demo@bluestar.com  /  demo123
 * Promo code:    BLUE10  (10% off)
 *
 * Want real photos? Put image files in ./bluestar_data/images/ and write the
 * file name in the "image" column of products.csv.
 */

import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.Timer;
import javax.swing.border.EmptyBorder;
import javax.swing.plaf.basic.BasicScrollBarUI;
import javax.swing.text.JTextComponent;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.List;
import java.util.function.*;

public class BlueStar {

    // =====================================================================
    //  THEME
    // =====================================================================
    static final Color NAVY = new Color(0x1F3556), BLUE = new Color(0x3F6190), SKY = new Color(0xE9EFF7),
            BG = new Color(0xF6F3EE), TEXT = new Color(0x1B2430), MUTED = new Color(0x7D8896),
            LINE = new Color(0xE3E6EB), ACCENT = new Color(0xF4915F), DANGER = new Color(0xD64545),
            OK = new Color(0x2E9E6B), STAR = new Color(0xF5B52E), WHITE = Color.WHITE,
            ART_BG = new Color(0xEDF1F6);
    static final String FONT = pickFont();
    static final String ARROW = new Font(FONT, Font.PLAIN, 12).canDisplay('\u2192') ? "\u2192" : ">";
    static final Cursor HAND = Cursor.getPredefinedCursor(Cursor.HAND_CURSOR);

    static String pickFont() {
        Set<String> have = new HashSet<>(Arrays.asList(
                GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()));
        for (String f : new String[]{"Segoe UI", "SF Pro Text", "Helvetica Neue", "Inter", "Roboto", "Arial", "Ubuntu", "DejaVu Sans"})
            if (have.contains(f)) return f;
        return Font.SANS_SERIF;
    }

    static Font font(int style, int size) { return new Font(FONT, style, size); }

    static Graphics2D g2(Graphics g) {
        Graphics2D x = (Graphics2D) g.create();
        x.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        x.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        x.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        x.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        return x;
    }

    static Color alpha(Color c, int a) { return new Color(c.getRed(), c.getGreen(), c.getBlue(), a); }

    static Color mix(Color a, Color b, double t) {
        return new Color((int) (a.getRed() + (b.getRed() - a.getRed()) * t),
                (int) (a.getGreen() + (b.getGreen() - a.getGreen()) * t),
                (int) (a.getBlue() + (b.getBlue() - a.getBlue()) * t));
    }

    static Color shade(Color c, double t) { return t >= 0 ? mix(c, Color.WHITE, t) : mix(c, Color.BLACK, -t); }

    static String money(double v) { return String.format(Locale.US, "$%.2f", v); }

    static String fit(String s, FontMetrics fm, int w) {
        if (fm.stringWidth(s) <= w) return s;
        String t = s;
        while (t.length() > 1 && fm.stringWidth(t + "...") > w) t = t.substring(0, t.length() - 1);
        return t + "...";
    }

    // small swing helpers ------------------------------------------------
    static JPanel vbox() {
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setOpaque(false);
        p.setAlignmentX(0f);
        return p;
    }

    static JComponent gap(int h) {
        JComponent s = (JComponent) Box.createVerticalStrut(h);
        s.setAlignmentX(0f);
        return s;
    }

    static <T extends JComponent> T left(T c) { c.setAlignmentX(0f); return c; }

    static <T extends JComponent> T fixH(T c) {
        c.setMaximumSize(new Dimension(Integer.MAX_VALUE, c.getPreferredSize().height));
        return c;
    }

    static JLabel label(String s, int style, int size, Color c) {
        JLabel l = new JLabel(s);
        l.setFont(font(style, size));
        l.setForeground(c);
        l.setAlignmentX(0f);
        return l;
    }

    static JLabel html(String body, int width, int size, Color c) {
        JLabel l = new JLabel("<html><body style='width:" + Math.max(80, width - 16) + "px'>" + body + "</body></html>");
        l.setFont(font(Font.PLAIN, size));
        l.setForeground(c);
        l.setAlignmentX(0f);
        return l;
    }

    // =====================================================================
    //  CSV
    // =====================================================================
    static List<String[]> parseCsv(String text) {
        if (text.startsWith("\uFEFF")) text = text.substring(1);
        List<String[]> rows = new ArrayList<>();
        List<String> cur = new ArrayList<>();
        StringBuilder sb = new StringBuilder();
        boolean q = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (q) {
                if (c == '"') {
                    if (i + 1 < text.length() && text.charAt(i + 1) == '"') { sb.append('"'); i++; } else q = false;
                } else sb.append(c);
            } else if (c == '"') q = true;
            else if (c == ',') { cur.add(sb.toString()); sb.setLength(0); }
            else if (c == '\n' || c == '\r') {
                if (c == '\r' && i + 1 < text.length() && text.charAt(i + 1) == '\n') i++;
                cur.add(sb.toString()); sb.setLength(0);
                if (!(cur.size() == 1 && cur.get(0).isEmpty())) rows.add(cur.toArray(new String[0]));
                cur = new ArrayList<>();
            } else sb.append(c);
        }
        if (sb.length() > 0 || !cur.isEmpty()) { cur.add(sb.toString()); rows.add(cur.toArray(new String[0])); }
        return rows;
    }

    static String esc(String s) {
        if (s == null) return "";
        if (s.contains(",") || s.contains("\"") || s.contains("\n") || s.contains("\r"))
            return "\"" + s.replace("\"", "\"\"") + "\"";
        return s;
    }

    static String col(String[] r, int i) { return i < r.length ? r[i] : ""; }

    static double num(String s, double d) { try { return Double.parseDouble(s.trim()); } catch (Exception e) { return d; } }

    // =====================================================================
    //  MODELS
    // =====================================================================
    static class Product {
        int id, reviews;
        String name, category, icon, badge = "", desc = "", image = "";
        double price, oldPrice, rating;
        List<String> sizes = new ArrayList<>(), colorNames = new ArrayList<>();
        List<Color> colors = new ArrayList<>();

        boolean sale() { return oldPrice > price; }
        int pct() { return (int) Math.round((1 - price / oldPrice) * 100); }
        Color color(int i) { return colors.get(Math.max(0, Math.min(i, colors.size() - 1))); }
    }

    static class User { String name, email, phone = "", address = "", hash, created = ""; }

    static class CartItem { Product p; String size, color; int qty; }

    static class Order {
        String id, email, date, status, items, name, phone, address, payment;
        double total;
    }

    // =====================================================================
    //  STORE  (CSV files)
    // =====================================================================
    static final String HOOD = "Cream:#E9E0D0;Blue:#44648F;Charcoal:#3A3F47;Olive:#7A8A62";
    static final String BASIC = "White:#F4F4F2;Black:#20242B;Navy:#2B3F66;Sand:#D9C7A6";
    static final String DARKS = "Black:#20242B;Navy:#2B3F66;Grey:#6D7580";
    static final String EARTH = "Khaki:#C2AE86;Navy:#2B3F66;Olive:#6F7A57;Black:#20242B";
    static final String DENIM = "Indigo:#34507A;Black:#2A2D33;Light Wash:#7FA0C8";
    static final String SHIRTC = "White:#F6F6F3;Sky:#A9C5E6;Navy:#2B3F66;Sand:#D9C7A6";
    static final String SUITC = "Charcoal:#3C424C;Navy:#24385E;Black:#1E2127";
    static final String SHOEC = "White:#F2F2EF;Black:#20242B;Navy:#2B3F66;Grey:#9AA1AB";
    static final String SZ = "S;M;L;XL;XXL", WAIST = "30;32;34;36;38;40", SHOE = "40;41;42;43;44;45",
            SUITSZ = "46;48;50;52;54", BELT = "85;95;105;115", ONE = "One Size";

    static final String[][] SEED = {
            {"Oversize Hoodie", "Hoodies", "hoodie", "59", "", HOOD, "4.8", "256", SZ, "NEW", "Relaxed oversize cut in heavyweight brushed fleece. Soft inside, structured outside, made for everyday comfort."},
            {"Street Hoodie", "Hoodies", "hoodie", "59", "", "Blue:#44648F;Charcoal:#3A3F47;Cream:#E9E0D0", "4.8", "192", SZ, "", "Classic pullover with a kangaroo pocket, ribbed cuffs and a roomy double-layer hood."},
            {"Tech Zip Hoodie", "Hoodies", "zip", "79", "", DARKS, "4.7", "118", SZ, "NEW", "Full-zip hoodie in a smooth stretch fabric. Clean lines, zip pockets, perfect for layering."},
            {"Logo Hoodie", "Hoodies", "hoodie", "65", "89", "Olive:#7A8A62;Black:#20242B;Navy:#2B3F66", "4.8", "205", SZ, "", "Midweight cotton hoodie with a small embroidered logo on the chest."},
            {"Essential Tee", "T-Shirts", "tee", "19", "", BASIC, "4.6", "540", SZ, "", "Your everyday crew-neck tee in soft combed cotton. Buy it in every color."},
            {"Premium Cotton Tee", "T-Shirts", "tee", "25", "", BASIC, "4.8", "312", SZ, "NEW", "Heavier 220 gsm cotton with a clean drape that keeps its shape wash after wash."},
            {"Oversize Tee", "T-Shirts", "tee", "27", "", "Sand:#D9C7A6;Black:#20242B;White:#F4F4F2", "4.7", "144", SZ, "", "Dropped shoulders and a boxy fit for a relaxed street look."},
            {"Classic Polo", "T-Shirts", "polo", "35", "49", "Navy:#2B3F66;White:#F6F6F3;Forest:#2F5D4A", "4.5", "167", SZ, "", "Breathable piqu\u00e9 polo with a two-button placket. Smart enough for the office, easy enough for weekends."},
            {"Oxford Shirt", "Shirts", "shirt", "49", "", SHIRTC, "4.7", "221", SZ, "", "Timeless button-down oxford with a regular fit and a soft collar that sits right."},
            {"Linen Shirt", "Shirts", "shirt", "55", "", "Sand:#D9C7A6;White:#F6F6F3;Olive:#8A9468", "4.6", "98", SZ, "NEW", "Light, airy linen for warm days. Relaxed fit with a natural textured look."},
            {"Flannel Shirt", "Shirts", "shirt", "45", "60", "Maroon:#7A2E3A;Forest:#2F5D4A;Navy:#2B3F66", "4.5", "132", SZ, "", "Brushed cotton flannel that feels warm and broken-in from day one."},
            {"Merino Sweater", "Knitwear", "sweater", "69", "", "Navy:#2B3F66;Grey:#9AA1AB;Burgundy:#6E2B3A;Cream:#E9E0D0", "4.8", "174", SZ, "", "Fine merino wool crew neck. Warm, light and naturally breathable."},
            {"Cable Knit Sweater", "Knitwear", "sweater", "74", "", "Cream:#E9E0D0;Forest:#2F5D4A;Navy:#2B3F66", "4.7", "89", SZ, "NEW", "Chunky cable knit with ribbed trims. A cozy classic for cold evenings."},
            {"Crewneck Sweatshirt", "Knitwear", "sweater", "45", "", "Grey:#9AA1AB;Navy:#2B3F66;Black:#20242B", "4.6", "201", SZ, "", "Soft loopback sweatshirt with a relaxed fit and ribbed collar."},
            {"Bomber Jacket", "Jackets", "jacket", "99", "", "Olive:#6F7A57;Black:#20242B;Navy:#2B3F66", "4.8", "143", SZ, "NEW", "Lightweight bomber with ribbed collar, cuffs and hem. Easy over anything."},
            {"Denim Jacket", "Jackets", "jacket", "89", "", DENIM, "4.7", "177", SZ, "", "Rigid denim trucker jacket with a classic fit that gets better with age."},
            {"Puffer Jacket", "Jackets", "jacket", "129", "169", DARKS, "4.8", "260", SZ, "", "Water-repellent puffer with warm recycled fill and a high collar for cold days."},
            {"Windbreaker", "Jackets", "jacket", "69", "", "Navy:#2B3F66;Black:#20242B;Sky:#7FA0C8", "4.5", "112", SZ, "", "Packable windproof shell. Just add it to your bag and forget about the weather."},
            {"Chino Pants", "Pants", "pants", "55", "", EARTH, "4.7", "330", WAIST, "", "Stretch cotton chinos with a tapered leg. The most versatile pants you'll own."},
            {"Cargo Pants", "Pants", "pants", "65", "", EARTH, "4.6", "150", WAIST, "NEW", "Utility cargo with roomy pockets and an adjustable hem. Built for movement."},
            {"Jogger Pants", "Pants", "pants", "45", "", DARKS, "4.7", "410", WAIST, "", "Soft fleece joggers with an elastic waist and cuffed ankles."},
            {"Tailored Trousers", "Pants", "pants", "79", "", "Charcoal:#3C424C;Navy:#24385E;Tan:#C2AE86", "4.6", "87", WAIST, "", "Pleat-free trousers with a clean crease. Dressy without feeling stiff."},
            {"Slim Fit Jeans", "Jeans", "jeans", "69", "", DENIM, "4.7", "380", WAIST, "", "Slim through the leg with just enough stretch to move comfortably all day."},
            {"Straight Jeans", "Jeans", "jeans", "75", "", DENIM, "4.6", "190", WAIST, "", "A true straight cut in sturdy denim. Sits at the waist, falls straight down."},
            {"Relaxed Jeans", "Jeans", "jeans", "72", "89", DENIM, "4.5", "121", WAIST, "", "Roomier seat and thigh with a gentle taper for a laid-back fit."},
            {"Chino Shorts", "Shorts", "shorts", "35", "", EARTH, "4.6", "160", WAIST, "", "Knee-length chino shorts in lightweight stretch cotton."},
            {"Cargo Shorts", "Shorts", "shorts", "39", "", EARTH, "4.5", "98", WAIST, "", "Relaxed cargo shorts with side pockets for everything you carry."},
            {"Swim Shorts", "Shorts", "shorts", "29", "", "Navy:#2B3F66;Teal:#2E8B9A;Coral:#E2735A", "4.4", "76", SZ, "", "Quick-dry swim shorts with a mesh liner and secure drawcord."},
            {"Classic Suit", "Suits", "suit", "249", "329", SUITC, "4.8", "64", SUITSZ, "", "Two-piece wool-blend suit with a tailored fit. Ready for meetings and weddings."},
            {"Slim Fit Blazer", "Suits", "suit", "149", "", "Navy:#24385E;Grey:#8A929C;Tan:#B89B72", "4.7", "58", SUITSZ, "NEW", "Unstructured slim blazer you can wear with chinos, jeans or a tie."},
            {"Three-Piece Suit", "Suits", "suit", "299", "", SUITC, "4.9", "41", SUITSZ, "", "Jacket, trousers and waistcoat in a fine woven fabric for formal occasions."},
            {"Track Jacket", "Sportswear", "track", "59", "", DARKS, "4.7", "133", SZ, "", "Zip-up track jacket with side stripes and a smooth lightweight feel."},
            {"Training Tee", "Sportswear", "tee", "25", "", DARKS, "4.6", "221", SZ, "", "Moisture-wicking tee that stays dry and light through every rep."},
            {"Running Shorts", "Sportswear", "shorts", "29", "", DARKS, "4.5", "174", SZ, "", "Ultra-light running shorts with a built-in brief and a zip pocket."},
            {"Training Joggers", "Sportswear", "pants", "49", "", DARKS, "4.7", "156", SZ, "", "Tapered stretch joggers that move with you in the gym and out."},
            {"Urban Sneakers", "Shoes", "sneaker", "89", "", SHOEC, "4.8", "402", SHOE, "NEW", "Clean low-top sneakers with a cushioned insole and a durable rubber sole."},
            {"Court Sneakers", "Shoes", "sneaker", "79", "", SHOEC, "4.6", "225", SHOE, "", "Retro court style in smooth leather-look uppers. Goes with everything."},
            {"Running Shoes", "Shoes", "sneaker", "99", "129", SHOEC, "4.7", "310", SHOE, "", "Responsive foam and a breathable knit upper for daily miles."},
            {"Baseball Cap", "Accessories", "cap", "19", "", "Navy:#2B3F66;Black:#20242B;Beige:#D9C7A6", "4.6", "214", ONE, "NEW", "Six-panel cotton cap with a curved brim and an adjustable strap."},
            {"Leather Belt", "Accessories", "belt", "29", "", "Brown:#6B4A32;Black:#20242B", "4.7", "188", BELT, "", "Full-grain leather belt with a brushed metal buckle."},
            {"Classic Watch", "Accessories", "watch", "129", "159", "Black:#20242B;Brown:#6B4A32;Navy:#2B3F66", "4.8", "97", ONE, "", "Minimal analog watch with a sapphire-style glass face and a comfortable strap."},
    };

    static class Store {
        final Path dir = Paths.get("bluestar_data");
        final List<Product> products = new ArrayList<>();
        final Map<String, User> users = new LinkedHashMap<>();
        final Map<String, List<CartItem>> carts = new HashMap<>();
        final Map<String, Set<Integer>> favs = new HashMap<>();
        final List<Order> orders = new ArrayList<>();

        Store() {
            try { Files.createDirectories(dir.resolve("images")); } catch (IOException e) { e.printStackTrace(); }
            if (!Files.exists(dir.resolve("products.csv"))) seedProducts();
            if (!Files.exists(dir.resolve("users.csv"))) seedUsers();
            loadProducts(); loadUsers(); loadCarts(); loadFavs(); loadOrders();
        }

        List<String[]> rows(String file) {
            Path p = dir.resolve(file);
            if (!Files.exists(p)) return new ArrayList<>();
            try {
                List<String[]> r = parseCsv(new String(Files.readAllBytes(p), StandardCharsets.UTF_8));
                if (!r.isEmpty()) r.remove(0);
                return r;
            } catch (IOException e) { e.printStackTrace(); return new ArrayList<>(); }
        }

        void save(String file, String header, List<String[]> rows) {
            StringBuilder sb = new StringBuilder(header).append("\n");
            for (String[] r : rows) {
                for (int i = 0; i < r.length; i++) { if (i > 0) sb.append(','); sb.append(esc(r[i])); }
                sb.append("\n");
            }
            try { Files.write(dir.resolve(file), sb.toString().getBytes(StandardCharsets.UTF_8)); }
            catch (IOException e) { e.printStackTrace(); }
        }

        // ---- products
        static final String PH = "id,name,category,icon,price,old_price,colors,rating,reviews,sizes,badge,image,description";

        void seedProducts() {
            List<String[]> r = new ArrayList<>();
            int id = 1;
            for (String[] s : SEED)
                r.add(new String[]{"" + id++, s[0], s[1], s[2], s[3], s[4], s[5], s[6], s[7], s[8], s[9], "", s[10]});
            save("products.csv", PH, r);
        }

        void loadProducts() {
            products.clear();
            for (String[] r : rows("products.csv")) {
                try {
                    Product p = new Product();
                    p.id = (int) num(col(r, 0), products.size() + 1);
                    p.name = col(r, 1); p.category = col(r, 2); p.icon = col(r, 3).isEmpty() ? "tee" : col(r, 3);
                    p.price = num(col(r, 4), 0); p.oldPrice = num(col(r, 5), 0);
                    for (String c : col(r, 6).split(";")) {
                        int i = c.indexOf(':');
                        if (i < 0) continue;
                        p.colorNames.add(c.substring(0, i).trim());
                        p.colors.add(Color.decode(c.substring(i + 1).trim()));
                    }
                    if (p.colors.isEmpty()) { p.colorNames.add("Default"); p.colors.add(BLUE); }
                    p.rating = num(col(r, 7), 4.5); p.reviews = (int) num(col(r, 8), 0);
                    for (String s : col(r, 9).split(";")) if (!s.trim().isEmpty()) p.sizes.add(s.trim());
                    if (p.sizes.isEmpty()) p.sizes.add("One Size");
                    p.badge = col(r, 10).trim().toUpperCase(); p.image = col(r, 11).trim(); p.desc = col(r, 12);
                    if (!p.name.isEmpty()) products.add(p);
                } catch (Exception e) { System.err.println("Bad product row skipped: " + Arrays.toString(r)); }
            }
        }

        Product product(int id) { for (Product p : products) if (p.id == id) return p; return null; }

        // ---- users
        static final String UH = "name,email,phone,address,password_hash,created";

        static String hash(String email, String pass) {
            try {
                byte[] d = MessageDigest.getInstance("SHA-256")
                        .digest(("bluestar:" + email.toLowerCase() + ":" + pass).getBytes(StandardCharsets.UTF_8));
                StringBuilder sb = new StringBuilder();
                for (byte b : d) sb.append(String.format("%02x", b));
                return sb.toString();
            } catch (Exception e) { return pass; }
        }

        void seedUsers() {
            List<String[]> r = new ArrayList<>();
            r.add(new String[]{"Demo User", "demo@bluestar.com", "", "", hash("demo@bluestar.com", "demo123"), today()});
            save("users.csv", UH, r);
        }

        void loadUsers() {
            users.clear();
            for (String[] r : rows("users.csv")) {
                User u = new User();
                u.name = col(r, 0); u.email = col(r, 1).toLowerCase(); u.phone = col(r, 2); u.address = col(r, 3);
                u.hash = col(r, 4); u.created = col(r, 5);
                if (!u.email.isEmpty()) users.put(u.email, u);
            }
        }

        void saveUsers() {
            List<String[]> r = new ArrayList<>();
            for (User u : users.values()) r.add(new String[]{u.name, u.email, u.phone, u.address, u.hash, u.created});
            save("users.csv", UH, r);
        }

        String register(String name, String email, String phone, String pass) {
            email = email.trim().toLowerCase();
            if (name.trim().length() < 2) return "Please enter your full name.";
            if (!email.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) return "Please enter a valid email address.";
            if (pass.length() < 6) return "Password must be at least 6 characters.";
            if (users.containsKey(email)) return "This email is already registered. Try logging in.";
            User u = new User();
            u.name = name.trim(); u.email = email; u.phone = phone.trim(); u.hash = hash(email, pass); u.created = today();
            users.put(email, u);
            saveUsers();
            return null;
        }

        User login(String email, String pass) {
            User u = users.get(email.trim().toLowerCase());
            return u != null && u.hash.equals(hash(u.email, pass)) ? u : null;
        }

        static String today() { return new SimpleDateFormat("yyyy-MM-dd").format(new Date()); }

        // ---- cart
        List<CartItem> cart(String key) { return carts.computeIfAbsent(key, k -> new ArrayList<>()); }

        void addToCart(String key, Product p, String size, String color, int qty) {
            for (CartItem c : cart(key))
                if (c.p == p && c.size.equals(size) && c.color.equals(color)) { c.qty += qty; saveCarts(); return; }
            CartItem c = new CartItem();
            c.p = p; c.size = size; c.color = color; c.qty = qty;
            cart(key).add(c);
            saveCarts();
        }

        void saveCarts() {
            List<String[]> r = new ArrayList<>();
            for (Map.Entry<String, List<CartItem>> e : carts.entrySet()) {
                if (e.getKey().isEmpty()) continue;
                for (CartItem c : e.getValue())
                    r.add(new String[]{e.getKey(), "" + c.p.id, c.size, c.color, "" + c.qty});
            }
            save("cart.csv", "email,product_id,size,color,qty", r);
        }

        void loadCarts() {
            for (String[] r : rows("cart.csv")) {
                Product p = product((int) num(col(r, 1), -1));
                if (p == null) continue;
                CartItem c = new CartItem();
                c.p = p; c.size = col(r, 2); c.color = col(r, 3); c.qty = Math.max(1, (int) num(col(r, 4), 1));
                cart(col(r, 0)).add(c);
            }
        }

        // ---- favorites
        Set<Integer> favs(String key) { return favs.computeIfAbsent(key, k -> new LinkedHashSet<>()); }

        boolean toggleFav(String key, int id) {
            Set<Integer> s = favs(key);
            boolean added = !s.remove(id);
            if (added) s.add(id);
            saveFavs();
            return added;
        }

        void saveFavs() {
            List<String[]> r = new ArrayList<>();
            for (Map.Entry<String, Set<Integer>> e : favs.entrySet()) {
                if (e.getKey().isEmpty()) continue;
                for (int id : e.getValue()) r.add(new String[]{e.getKey(), "" + id});
            }
            save("favorites.csv", "email,product_id", r);
        }

        void loadFavs() {
            for (String[] r : rows("favorites.csv")) favs(col(r, 0)).add((int) num(col(r, 1), -1));
        }

        // ---- orders
        static final String OH = "order_id,email,date,total,status,items,ship_name,ship_phone,ship_address,payment";

        void loadOrders() {
            orders.clear();
            for (String[] r : rows("orders.csv")) {
                Order o = new Order();
                o.id = col(r, 0); o.email = col(r, 1); o.date = col(r, 2); o.total = num(col(r, 3), 0);
                o.status = col(r, 4); o.items = col(r, 5); o.name = col(r, 6); o.phone = col(r, 7);
                o.address = col(r, 8); o.payment = col(r, 9);
                orders.add(o);
            }
        }

        void saveOrders() {
            List<String[]> r = new ArrayList<>();
            for (Order o : orders)
                r.add(new String[]{o.id, o.email, o.date, String.format(Locale.US, "%.2f", o.total), o.status,
                        o.items, o.name, o.phone, o.address, o.payment});
            save("orders.csv", OH, r);
        }

        Order placeOrder(User u, List<CartItem> items, double total, String name, String phone, String addr, String pay) {
            Order o = new Order();
            o.id = "BS-" + (10001 + orders.size());
            o.email = u.email; o.total = total; o.status = "Processing"; o.name = name; o.phone = phone;
            o.address = addr; o.payment = pay;
            o.date = new SimpleDateFormat("yyyy-MM-dd HH:mm").format(new Date());
            StringBuilder sb = new StringBuilder();
            for (CartItem c : items) {
                if (sb.length() > 0) sb.append(';');
                sb.append(c.p.id).append('~').append(c.size).append('~').append(c.color).append('~')
                        .append(c.qty).append('~').append(String.format(Locale.US, "%.2f", c.p.price));
            }
            o.items = sb.toString();
            orders.add(o);
            saveOrders();
            return o;
        }

        List<Order> ordersOf(String email) {
            List<Order> r = new ArrayList<>();
            for (Order o : orders) if (o.email.equals(email)) r.add(0, o);
            return r;
        }
    }

    // =====================================================================
    //  ICONS + GARMENT ART  (everything is drawn in code, no image files)
    // =====================================================================
    static Path2D star(double cx, double cy, double ro, double ri, int n) {
        Path2D.Double p = new Path2D.Double();
        for (int i = 0; i < n * 2; i++) {
            double a = -Math.PI / 2 + i * Math.PI / n, r = i % 2 == 0 ? ro : ri;
            double x = cx + Math.cos(a) * r, y = cy + Math.sin(a) * r;
            if (i == 0) p.moveTo(x, y); else p.lineTo(x, y);
        }
        p.closePath();
        return p;
    }

    static Path2D poly(double... c) {
        Path2D.Double p = new Path2D.Double();
        p.moveTo(c[0], c[1]);
        for (int i = 2; i < c.length; i += 2) p.lineTo(c[i], c[i + 1]);
        p.closePath();
        return p;
    }

    static void icon(Graphics2D g0, String n, double x, double y, double s, Color c, boolean fill) {
        Graphics2D g = (Graphics2D) g0.create();
        g.translate(x, y);
        g.scale(s / 24.0, s / 24.0);
        g.setColor(c);
        g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        switch (n) {
            case "search":
                g.draw(new Ellipse2D.Double(3, 3, 13, 13)); g.draw(new Line2D.Double(14.5, 14.5, 21, 21)); break;
            case "bag":
                g.draw(new RoundRectangle2D.Double(4, 8, 16, 13, 4, 4));
                g.draw(new Arc2D.Double(8, 3, 8, 10, 0, 180, Arc2D.OPEN)); break;
            case "heart": {
                Path2D.Double p = new Path2D.Double();
                p.moveTo(12, 21); p.curveTo(4, 14.5, 2, 11, 2, 8); p.curveTo(2, 4.5, 5, 3, 7.3, 3);
                p.curveTo(9.5, 3, 11, 4.3, 12, 6); p.curveTo(13, 4.3, 14.5, 3, 16.7, 3);
                p.curveTo(19, 3, 22, 4.5, 22, 8); p.curveTo(22, 11, 20, 14.5, 12, 21); p.closePath();
                if (fill) g.fill(p); else g.draw(p);
                break;
            }
            case "home": {
                Path2D p = poly(3, 11, 12, 3, 21, 11, 21, 21, 15, 21, 15, 14, 9, 14, 9, 21, 3, 21);
                if (fill) g.fill(p); else g.draw(p);
                break;
            }
            case "grid":
                for (int i = 0; i < 2; i++) for (int j = 0; j < 2; j++) {
                    RoundRectangle2D r = new RoundRectangle2D.Double(3 + i * 11, 3 + j * 11, 7.5, 7.5, 2, 2);
                    if (fill) g.fill(r); else g.draw(r);
                }
                break;
            case "user":
                g.draw(new Ellipse2D.Double(7.5, 3, 9, 9));
                g.draw(new Arc2D.Double(4, 14, 16, 16, 0, 180, Arc2D.OPEN)); break;
            case "back":
                g.draw(new Line2D.Double(15, 5, 8, 12)); g.draw(new Line2D.Double(8, 12, 15, 19)); break;
            case "menu":
                for (int i = 0; i < 3; i++) g.draw(new Line2D.Double(4, 6 + i * 6, 20, 6 + i * 6)); break;
            case "close":
                g.draw(new Line2D.Double(6, 6, 18, 18)); g.draw(new Line2D.Double(18, 6, 6, 18)); break;
            case "plus":
                g.draw(new Line2D.Double(12, 5, 12, 19)); g.draw(new Line2D.Double(5, 12, 19, 12)); break;
            case "minus":
                g.draw(new Line2D.Double(5, 12, 19, 12)); break;
            case "check":
                g.setStroke(new BasicStroke(2.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.draw(new Line2D.Double(4.5, 12.5, 10, 18)); g.draw(new Line2D.Double(10, 18, 19.5, 6.5)); break;
            case "star": {
                Path2D p = star(12, 12.8, 10.5, 4.4, 5);
                if (fill) g.fill(p); else g.draw(p);
                break;
            }
            case "trash":
                g.draw(new Line2D.Double(4, 7, 20, 7));
                g.draw(new RoundRectangle2D.Double(6, 7, 12, 14, 3, 3));
                g.draw(new Line2D.Double(10, 11, 10, 17)); g.draw(new Line2D.Double(14, 11, 14, 17));
                g.draw(new Line2D.Double(9, 7, 9, 4)); g.draw(new Line2D.Double(9, 4, 15, 4)); g.draw(new Line2D.Double(15, 4, 15, 7));
                break;
            case "truck":
                g.draw(new RoundRectangle2D.Double(1.5, 5.5, 13, 11, 2, 2));
                g.draw(poly(14.5, 9, 19, 9, 22.5, 12.5, 22.5, 16.5, 14.5, 16.5));
                g.draw(new Ellipse2D.Double(4, 16, 4, 4)); g.draw(new Ellipse2D.Double(16, 16, 4, 4)); break;
            case "layers":
                g.draw(poly(12, 3, 22, 8.5, 12, 14, 2, 8.5));
                g.draw(new Line2D.Double(2, 12.5, 12, 18)); g.draw(new Line2D.Double(12, 18, 22, 12.5));
                g.draw(new Line2D.Double(2, 16.5, 12, 22)); g.draw(new Line2D.Double(12, 22, 22, 16.5)); break;
            case "leaf": {
                Path2D.Double p = new Path2D.Double();
                p.moveTo(5, 19); p.curveTo(5, 9, 11, 4, 20, 4); p.curveTo(20, 13, 15, 19, 5, 19); p.closePath();
                g.draw(p); g.draw(new Line2D.Double(5, 19, 13, 11)); break;
            }
            default: break;
        }
        g.dispose();
    }

    static void body(Graphics2D g, Shape s, Color base) {
        g.setPaint(new GradientPaint(0, 0, shade(base, 0.14), 100, 100, shade(base, -0.10)));
        g.fill(s);
        g.setStroke(new BasicStroke(1.3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(alpha(shade(base, -0.42), 150));
        g.draw(s);
    }

    static Path2D topPath(boolean lng, boolean wide) {
        Path2D.Double p = new Path2D.Double();
        if (wide) {
            p.moveTo(34, 18); p.lineTo(14, 26); p.lineTo(4, 74); p.lineTo(18, 78); p.lineTo(26, 46); p.lineTo(24, 86);
            p.lineTo(76, 86); p.lineTo(74, 46); p.lineTo(82, 78); p.lineTo(96, 74); p.lineTo(86, 26); p.lineTo(66, 18);
            p.quadTo(50, 34, 34, 18);
        } else if (lng) {
            p.moveTo(36, 14); p.lineTo(18, 22); p.lineTo(6, 70); p.lineTo(18, 74); p.lineTo(26, 44); p.lineTo(26, 88);
            p.lineTo(74, 88); p.lineTo(74, 44); p.lineTo(82, 74); p.lineTo(94, 70); p.lineTo(82, 22); p.lineTo(64, 14);
            p.quadTo(50, 26, 36, 14);
        } else {
            p.moveTo(36, 14); p.lineTo(18, 22); p.lineTo(6, 44); p.lineTo(20, 50); p.lineTo(26, 40); p.lineTo(26, 88);
            p.lineTo(74, 88); p.lineTo(74, 40); p.lineTo(80, 50); p.lineTo(94, 44); p.lineTo(82, 22); p.lineTo(64, 14);
            p.quadTo(50, 26, 36, 14);
        }
        p.closePath();
        return p;
    }

    static final BasicStroke S1 = new BasicStroke(1.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
    static final BasicStroke S2 = new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
    static final BasicStroke S3 = new BasicStroke(3.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);

    static void mirrorLine(Graphics2D g, double x1, double y1, double x2, double y2) {
        g.draw(new Line2D.Double(x1, y1, x2, y2));
        g.draw(new Line2D.Double(100 - x1, y1, 100 - x2, y2));
    }

    static void top(Graphics2D g, String icon, Color base) {
        boolean hood = icon.equals("hoodie") || icon.equals("zip");
        boolean wide = hood || icon.equals("jacket") || icon.equals("track");
        boolean lng = wide || icon.equals("sweater") || icon.equals("shirt") || icon.equals("suit");
        Color dk = alpha(shade(base, -0.45), 150), band = alpha(shade(base, -0.5), 80);
        if (hood) {
            Path2D.Double h = new Path2D.Double();
            h.moveTo(30, 24); h.curveTo(24, -4, 76, -4, 70, 24); h.quadTo(50, 36, 30, 24); h.closePath();
            body(g, h, shade(base, -0.06));
        }
        body(g, topPath(lng, wide), base);
        g.setStroke(S1); g.setColor(dk);
        if (wide) mirrorLine(g, 14, 26, 26, 46); else mirrorLine(g, 18, 22, 26, lng ? 44 : 40);
        // cuffs
        g.setStroke(S3); g.setColor(band);
        if (wide) mirrorLine(g, 5.4, 70.5, 18.6, 74.5);
        else if (lng) mirrorLine(g, 7, 66.5, 18.6, 70.5);
        else mirrorLine(g, 7.5, 41, 20.5, 47);
        g.setStroke(S1);
        switch (icon) {
            case "hoodie":
            case "zip": {
                Path2D.Double o = new Path2D.Double();
                o.moveTo(34, 18); o.quadTo(50, 4, 66, 18); o.quadTo(50, 34, 34, 18); o.closePath();
                g.setColor(alpha(shade(base, -0.55), 215)); g.fill(o);
                g.setColor(band); g.fill(new Rectangle2D.Double(24, 82, 52, 4));
                if (icon.equals("hoodie")) {
                    g.setStroke(S2); g.setColor(alpha(Color.WHITE, 235));
                    g.draw(new Line2D.Double(44, 27, 43, 45)); g.draw(new Line2D.Double(56, 27, 57, 45));
                    g.setStroke(S1);
                    Path2D pk = poly(32, 62, 68, 62, 74, 82, 26, 82);
                    g.setColor(alpha(shade(base, -0.5), 32)); g.fill(pk); g.setColor(dk); g.draw(pk);
                } else {
                    g.setStroke(S2); g.setColor(alpha(shade(base, -0.5), 190));
                    g.draw(new Line2D.Double(50, 28, 50, 86));
                    g.setStroke(S1); g.setColor(alpha(Color.WHITE, 220));
                    g.fill(new RoundRectangle2D.Double(48.6, 30, 2.8, 7, 1, 1));
                    g.setColor(dk);
                    g.draw(new Line2D.Double(31, 62, 34, 80)); g.draw(new Line2D.Double(69, 62, 66, 80));
                }
                break;
            }
            case "tee": {
                g.setStroke(S2); g.setColor(alpha(shade(base, -0.5), 110));
                Path2D.Double n = new Path2D.Double(); n.moveTo(36, 14); n.quadTo(50, 26, 64, 14); g.draw(n);
                break;
            }
            case "polo":
            case "shirt": {
                Path2D l = poly(36, 14, 50, 25, 43, 37, 30, 22), r = poly(64, 14, 50, 25, 57, 37, 70, 22);
                g.setColor(shade(base, 0.18)); g.fill(l); g.fill(r);
                g.setColor(dk); g.draw(l); g.draw(r);
                int end = icon.equals("polo") ? 46 : 88;
                g.draw(new Line2D.Double(50, 25, 50, end));
                g.setColor(alpha(shade(base, -0.5), 200));
                for (double by = 36; by < end - 4; by += icon.equals("polo") ? 8 : 11)
                    g.fill(new Ellipse2D.Double(48.7, by, 2.6, 2.6));
                if (icon.equals("shirt")) {
                    g.setColor(dk); g.draw(new Rectangle2D.Double(58, 44, 11, 11));
                    g.setColor(band); g.fill(new Rectangle2D.Double(26, 84, 48, 4));
                }
                break;
            }
            case "sweater": {
                g.setStroke(new BasicStroke(4.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.setColor(alpha(shade(base, -0.28), 230));
                Path2D.Double n = new Path2D.Double(); n.moveTo(36, 14); n.quadTo(50, 26, 64, 14); g.draw(n);
                g.setStroke(new BasicStroke(1f)); g.setColor(alpha(shade(base, -0.5), 40));
                for (double x = 31; x <= 69; x += 5) g.draw(new Line2D.Double(x, 32, x, 80));
                g.setColor(band); g.fill(new Rectangle2D.Double(26, 82, 48, 6));
                g.setColor(alpha(shade(base, -0.5), 70));
                for (double x = 29; x < 74; x += 4) g.draw(new Line2D.Double(x, 82, x, 88));
                break;
            }
            case "jacket":
            case "track": {
                Path2D.Double c = new Path2D.Double();
                c.moveTo(33, 19);
                c.lineTo(35, 7); c.quadTo(50, 14, 65, 7); c.lineTo(67, 19); c.quadTo(50, 35, 33, 19); c.closePath();
                body(g, c, shade(base, -0.04));
                g.setStroke(S2); g.setColor(alpha(shade(base, -0.5), 190));
                g.draw(new Line2D.Double(50, 24, 50, 86));
                g.setStroke(S1); g.setColor(alpha(Color.WHITE, 220));
                g.fill(new RoundRectangle2D.Double(48.6, 28, 2.8, 7, 1, 1));
                g.setColor(dk);
                g.draw(new Line2D.Double(31, 60, 34, 78)); g.draw(new Line2D.Double(69, 60, 66, 78));
                g.setColor(band); g.fill(new Rectangle2D.Double(24, 82, 52, 4));
                if (icon.equals("track")) {
                    g.setStroke(S2); g.setColor(alpha(Color.WHITE, 235));
                    mirrorLine(g, 12.5, 30, 8.6, 70); mirrorLine(g, 29, 48, 28.2, 80);
                }
                break;
            }
            case "suit": {
                Path2D v = poly(40, 16, 60, 16, 50, 60);
                g.setColor(new Color(0xF4F4F2)); g.fill(v); g.setColor(dk); g.draw(v);
                Path2D l = poly(32, 21, 40, 16, 50, 60, 41, 50), r = poly(68, 21, 60, 16, 50, 60, 59, 50);
                g.setColor(shade(base, 0.1)); g.fill(l); g.fill(r); g.setColor(dk); g.draw(l); g.draw(r);
                g.setColor(new Color(0x24385E)); g.fill(poly(48.4, 22, 51.6, 22, 52.4, 30, 50, 52, 47.6, 30));
                g.setColor(alpha(shade(base, -0.5), 220));
                g.fill(new Ellipse2D.Double(48.6, 66, 2.8, 2.8)); g.fill(new Ellipse2D.Double(48.6, 74, 2.8, 2.8));
                g.setColor(dk); g.draw(new Line2D.Double(58, 62, 68, 62));
                break;
            }
            default: break;
        }
    }

    static void bottoms(Graphics2D g, Color base, boolean jeans) {
        body(g, poly(28, 8, 72, 8, 77, 93, 56, 93, 50, 38, 44, 93, 23, 93), base);
        Color dk = alpha(shade(base, -0.45), 150);
        g.setColor(alpha(shade(base, -0.5), 70)); g.fill(poly(28, 8, 72, 8, 72.4, 15, 27.6, 15));
        g.setStroke(S1); g.setColor(dk);
        g.draw(new Line2D.Double(50, 15, 50, 38));
        Path2D.Double l = new Path2D.Double(), r = new Path2D.Double();
        l.moveTo(29, 15); l.quadTo(38, 17, 38, 30);
        r.moveTo(71, 15); r.quadTo(62, 17, 62, 30);
        g.draw(l); g.draw(r);
        for (double x : new double[]{33, 50, 67}) g.fill(new Rectangle2D.Double(x - 1, 6.5, 2, 10));
        if (jeans) {
            g.setStroke(new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10, new float[]{3, 2}, 0));
            g.setColor(alpha(new Color(0xF2C879), 200));
            g.draw(l); g.draw(r);
            mirrorLine(g, 26.5, 20, 24.5, 90); mirrorLine(g, 73.5, 20, 75.5, 90);
            g.setColor(alpha(new Color(0xD9A441), 230));
            g.fill(new Ellipse2D.Double(37.2, 28, 2.4, 2.4)); g.fill(new Ellipse2D.Double(60.4, 28, 2.4, 2.4));
        } else {
            g.setColor(alpha(shade(base, -0.5), 60));
            g.draw(new Line2D.Double(37, 44, 35, 90)); g.draw(new Line2D.Double(63, 44, 65, 90));
        }
    }

    static void shorts(Graphics2D g, Color base) {
        body(g, poly(26, 14, 74, 14, 82, 64, 54, 64, 50, 38, 46, 64, 18, 64), base);
        g.setColor(alpha(shade(base, -0.5), 70)); g.fill(poly(26, 14, 74, 14, 74.5, 21, 25.5, 21));
        g.setStroke(S1); g.setColor(alpha(shade(base, -0.45), 150));
        g.draw(new Line2D.Double(50, 21, 50, 38));
        g.setStroke(S2); g.setColor(alpha(Color.WHITE, 230));
        g.draw(new Line2D.Double(46, 21, 44, 33)); g.draw(new Line2D.Double(54, 21, 56, 33));
    }

    static void sneaker(Graphics2D g, Color base) {
        Path2D.Double up = new Path2D.Double();
        up.moveTo(8, 66); up.lineTo(8, 42); up.quadTo(8, 38, 14, 38); up.lineTo(28, 38); up.quadTo(37, 38, 43, 32);
        up.lineTo(49, 27); up.quadTo(56, 24, 61, 31); up.quadTo(70, 47, 88, 54); up.quadTo(97, 58, 95, 66); up.closePath();
        body(g, up, base);
        Path2D.Double toe = new Path2D.Double();
        toe.moveTo(80, 52); toe.quadTo(95, 58, 95, 66); toe.lineTo(70, 66); toe.quadTo(72, 58, 80, 52); toe.closePath();
        g.setColor(alpha(shade(base, -0.5), 45)); g.fill(toe);
        g.setStroke(S2); g.setColor(alpha(Color.WHITE, 225));
        g.draw(new Line2D.Double(47, 35, 55, 40)); g.draw(new Line2D.Double(52, 30.5, 60, 36)); g.draw(new Line2D.Double(57, 28, 64, 33));
        Path2D.Double sw = new Path2D.Double(); sw.moveTo(16, 60); sw.quadTo(38, 50, 62, 58);
        g.setStroke(S3); g.setColor(alpha(Color.WHITE, 200)); g.draw(sw);
        RoundRectangle2D sole = new RoundRectangle2D.Double(5, 65, 92, 13, 10, 10);
        g.setColor(new Color(0xF4F2EE)); g.fill(sole);
        g.setStroke(S1); g.setColor(alpha(shade(base, -0.5), 140)); g.draw(sole);
        g.setColor(new Color(0, 0, 0, 28)); g.fill(new Rectangle2D.Double(8, 73, 86, 3.5));
    }

    static void cap(Graphics2D g, Color base) {
        Path2D.Double dome = new Path2D.Double();
        dome.moveTo(16, 64); dome.curveTo(14, 30, 40, 18, 58, 24); dome.curveTo(74, 28, 82, 44, 84, 64); dome.closePath();
        body(g, dome, base);
        Path2D.Double brim = new Path2D.Double();
        brim.moveTo(58, 62); brim.quadTo(86, 56, 99, 67); brim.quadTo(96, 73, 80, 73); brim.lineTo(55, 68); brim.closePath();
        body(g, brim, shade(base, -0.12));
        g.setStroke(S1); g.setColor(alpha(shade(base, -0.5), 110));
        Path2D.Double a = new Path2D.Double(); a.moveTo(46, 22); a.quadTo(58, 40, 54, 64); g.draw(a);
        Path2D.Double b = new Path2D.Double(); b.moveTo(46, 22); b.quadTo(34, 40, 30, 64); g.draw(b);
        g.setColor(shade(base, -0.2)); g.fill(new Ellipse2D.Double(42.5, 19, 7, 7));
        g.setColor(alpha(shade(base, -0.5), 150)); g.draw(new Ellipse2D.Double(42.5, 19, 7, 7));
    }

    static void belt(Graphics2D g, Color base) {
        g.setStroke(new BasicStroke(10f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(alpha(shade(base, -0.45), 150)); g.draw(new Ellipse2D.Double(14, 18, 72, 72));
        g.setStroke(new BasicStroke(8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setPaint(new GradientPaint(0, 20, shade(base, 0.2), 0, 90, shade(base, -0.08)));
        g.draw(new Ellipse2D.Double(14, 18, 72, 72));
        g.setStroke(new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10, new float[]{3, 2.5f}, 0));
        g.setColor(alpha(Color.WHITE, 110)); g.draw(new Ellipse2D.Double(18, 22, 64, 64));
        g.setColor(alpha(shade(base, -0.55), 220));
        for (int i = 0; i < 4; i++) g.fill(new Ellipse2D.Double(80, 44 + i * 7, 2.6, 2.6));
        g.setStroke(new BasicStroke(5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(0xB9C0CA)); g.draw(new RoundRectangle2D.Double(38, 6, 24, 20, 6, 6));
        g.setStroke(S2); g.setColor(new Color(0x8D96A3)); g.draw(new Line2D.Double(50, 11, 50, 26));
    }

    static void watch(Graphics2D g, Color base) {
        body(g, new RoundRectangle2D.Double(37, 2, 26, 38, 8, 8), base);
        body(g, new RoundRectangle2D.Double(37, 60, 26, 38, 8, 8), base);
        g.setPaint(new GradientPaint(25, 25, new Color(0xE9EDF2), 75, 75, new Color(0x9AA3AF)));
        g.fill(new Ellipse2D.Double(23, 23, 54, 54));
        g.setStroke(S1); g.setColor(alpha(new Color(0x4A5361), 200)); g.draw(new Ellipse2D.Double(23, 23, 54, 54));
        g.setColor(new Color(0xF7F8FA)); g.fill(new Ellipse2D.Double(28, 28, 44, 44));
        g.setColor(alpha(new Color(0x4A5361), 90)); g.draw(new Ellipse2D.Double(28, 28, 44, 44));
        g.setColor(new Color(0x2B3340));
        for (int i = 0; i < 12; i++) {
            double a = i * Math.PI / 6, r1 = i % 3 == 0 ? 16 : 18.5;
            g.draw(new Line2D.Double(50 + Math.cos(a) * r1, 50 + Math.sin(a) * r1, 50 + Math.cos(a) * 20, 50 + Math.sin(a) * 20));
        }
        g.setStroke(S2); g.draw(new Line2D.Double(50, 50, 50, 36)); g.draw(new Line2D.Double(50, 50, 60, 54));
        g.setColor(ACCENT); g.fill(new Ellipse2D.Double(48, 48, 4, 4));
    }

    static void garment(Graphics2D g0, String icon, Color base, double x, double y, double size) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.translate(x, y);
        g.scale(size / 100.0, size / 100.0);
        double sy = -1;
        switch (icon) {
            case "sneaker": sy = 81; g.translate(0, 4); break;
            case "cap": sy = 75; g.translate(0, 8); break;
            case "belt": case "watch": break;
            default: sy = 92;
        }
        if (sy > 0) { g.setColor(new Color(0, 0, 0, 24)); g.fill(new Ellipse2D.Double(16, sy, 68, 6)); }
        switch (icon) {
            case "pants": bottoms(g, base, false); break;
            case "jeans": bottoms(g, base, true); break;
            case "shorts": shorts(g, base); break;
            case "sneaker": sneaker(g, base); break;
            case "cap": cap(g, base); break;
            case "belt": belt(g, base); break;
            case "watch": watch(g, base); break;
            default: top(g, icon, base);
        }
        g.dispose();
    }

    static final Map<String, BufferedImage> IMGS = new HashMap<>();

    static BufferedImage loadImg(String name) {
        if (IMGS.containsKey(name)) return IMGS.get(name);
        BufferedImage im = null;
        try {
            File f = new File(name);
            if (!f.exists()) f = new File("bluestar_data/images/" + name);
            if (f.exists()) im = ImageIO.read(f);
        } catch (Exception e) { /* ignore */ }
        IMGS.put(name, im);
        return im;
    }

    /** Draws the product picture (real image if provided, otherwise the drawn garment) inside a box. */
    static void art(Graphics2D g, Product p, Color c, double x, double y, double w, double h) {
        BufferedImage im = p.image.isEmpty() ? null : loadImg(p.image);
        if (im != null) {
            double s = Math.max(w / im.getWidth(), h / im.getHeight()), iw = im.getWidth() * s, ih = im.getHeight() * s;
            Shape old = g.getClip();
            g.clip(new Rectangle2D.Double(x, y, w, h));
            g.drawImage(im, (int) (x + (w - iw) / 2), (int) (y + (h - ih) / 2), (int) iw, (int) ih, null);
            g.setClip(old);
        } else {
            double s = Math.min(w, h) * 0.8;
            garment(g, p.icon, c, x + (w - s) / 2, y + (h - s) / 2, s);
        }
    }

    // =====================================================================
    //  LAYOUT HELPERS
    // =====================================================================
    /** Lays out its single child at min(width, maxW), centered horizontally (and optionally vertically). */
    static class CenterLayout implements LayoutManager {
        final int maxW, pad, vpad;
        final boolean vcenter;
        CenterLayout(int maxW, int pad, int vpad, boolean vcenter) { this.maxW = maxW; this.pad = pad; this.vpad = vpad; this.vcenter = vcenter; }
        public void addLayoutComponent(String n, Component c) { }
        public void removeLayoutComponent(Component c) { }
        public Dimension preferredLayoutSize(Container p) {
            if (p.getComponentCount() == 0) return new Dimension(0, 0);
            Dimension d = p.getComponent(0).getPreferredSize();
            return new Dimension(Math.min(d.width, maxW) + 2 * pad, d.height + 2 * vpad);
        }
        public Dimension minimumLayoutSize(Container p) { return new Dimension(100, 50); }
        public void layoutContainer(Container p) {
            if (p.getComponentCount() == 0) return;
            Component c = p.getComponent(0);
            int w = Math.max(100, Math.min(maxW, p.getWidth() - 2 * pad)), h = c.getPreferredSize().height;
            int y = vcenter ? Math.max(vpad, (p.getHeight() - h) / 2) : vpad;
            c.setBounds((p.getWidth() - w) / 2, y, w, h);
        }
    }

    static class Page extends JPanel implements Scrollable {
        Page(JComponent inner, int maxW, int pad, int vpad, boolean vcenter, Color bg) {
            super(new CenterLayout(maxW, pad, vpad, vcenter));
            setBackground(bg);
            add(inner);
        }
        public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 28; }
        public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return Math.max(60, r.height - 60); }
        public boolean getScrollableTracksViewportWidth() { return true; }
        public boolean getScrollableTracksViewportHeight() {
            return getParent() instanceof JViewport && getParent().getHeight() > getPreferredSize().height;
        }
    }

    static class SlimBar extends BasicScrollBarUI {
        JButton zero() {
            JButton b = new JButton();
            b.setPreferredSize(new Dimension(0, 0)); b.setMinimumSize(new Dimension(0, 0)); b.setMaximumSize(new Dimension(0, 0));
            return b;
        }
        protected JButton createDecreaseButton(int o) { return zero(); }
        protected JButton createIncreaseButton(int o) { return zero(); }
        protected void paintTrack(Graphics g, JComponent c, Rectangle r) { }
        protected void paintThumb(Graphics g0, JComponent c, Rectangle r) {
            if (r.isEmpty() || !scrollbar.isEnabled()) return;
            Graphics2D g = g2(g0);
            g.setColor(alpha(NAVY, isDragging ? 150 : 90));
            g.fillRoundRect(r.x + 2, r.y + 2, r.width - 4, r.height - 4, r.width - 4, r.width - 4);
            g.dispose();
        }
    }

    static JScrollPane scroller(Component view) {
        JScrollPane sp = new JScrollPane(view, ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED, ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        sp.setBorder(null);
        sp.getViewport().setBackground(BG);
        sp.getVerticalScrollBar().setUI(new SlimBar());
        sp.getVerticalScrollBar().setPreferredSize(new Dimension(10, 0));
        sp.getVerticalScrollBar().setOpaque(false);
        sp.getVerticalScrollBar().setUnitIncrement(28);
        return sp;
    }

    // =====================================================================
    //  UI COMPONENTS
    // =====================================================================
    static class Card extends JPanel {
        int r; Color bg = WHITE, border = LINE;
        Card(LayoutManager lm, int r) { super(lm); this.r = r; setOpaque(false); }
        protected void paintComponent(Graphics g0) {
            Graphics2D g = g2(g0);
            g.setColor(bg); g.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, r * 2, r * 2);
            if (border != null) { g.setColor(border); g.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, r * 2, r * 2); }
            g.dispose();
        }
    }

    static class RButton extends JButton {
        enum Kind { PRIMARY, ACCENT, OUTLINE, GHOST, LIGHT, DANGER }
        final Kind kind; boolean hover, down;

        RButton(String text, Kind kind) {
            super(text);
            this.kind = kind;
            setContentAreaFilled(false); setBorderPainted(false); setFocusPainted(false); setOpaque(false);
            setFont(font(Font.BOLD, 14));
            setBorder(new EmptyBorder(13, 26, 13, 26));
            setCursor(HAND);
            setForeground(kind == Kind.PRIMARY ? WHITE : kind == Kind.DANGER ? DANGER : NAVY);
            addMouseListener(new MouseAdapter() {
                public void mouseEntered(MouseEvent e) { hover = true; repaint(); }
                public void mouseExited(MouseEvent e) { hover = false; down = false; repaint(); }
                public void mousePressed(MouseEvent e) { down = true; repaint(); }
                public void mouseReleased(MouseEvent e) { down = false; repaint(); }
            });
        }

        RButton withAction(Runnable r) { addActionListener(e -> r.run()); return this; }

        RButton small() { setFont(font(Font.BOLD, 13)); setBorder(new EmptyBorder(9, 20, 9, 20)); return this; }

        protected void paintComponent(Graphics g0) {
            Graphics2D g = g2(g0);
            int w = getWidth(), h = getHeight();
            Color bg = null, bd = null;
            switch (kind) {
                case PRIMARY: bg = hover ? BLUE : NAVY; break;
                case ACCENT: bg = hover ? shade(ACCENT, 0.12) : ACCENT; break;
                case OUTLINE: bg = hover ? SKY : WHITE; bd = alpha(NAVY, 90); break;
                case LIGHT: bg = hover ? shade(SKY, -0.04) : SKY; break;
                case DANGER: bg = hover ? new Color(0xFDECEC) : WHITE; bd = alpha(DANGER, 120); break;
                default: if (hover) bg = SKY;
            }
            if (down && bg != null) bg = shade(bg, -0.06);
            if (bg != null) { g.setColor(bg); g.fillRoundRect(0, 0, w - 1, h - 1, h, h); }
            if (bd != null) { g.setColor(bd); g.setStroke(new BasicStroke(1.4f)); g.drawRoundRect(0, 0, w - 1, h - 1, h, h); }
            g.dispose();
            super.paintComponent(g0);
        }
    }

    static RButton stretch(RButton b) {
        b.setAlignmentX(0f);
        b.setMaximumSize(new Dimension(Integer.MAX_VALUE, b.getPreferredSize().height));
        return b;
    }

    static void setupField(JTextComponent t, int left, int right) {
        t.setOpaque(false);
        t.setBorder(new EmptyBorder(12, left, 12, right));
        t.setFont(font(Font.PLAIN, 14));
        t.setForeground(TEXT);
        t.setCaretColor(NAVY);
        t.setSelectionColor(alpha(BLUE, 90));
        t.addFocusListener(new FocusAdapter() {
            public void focusGained(FocusEvent e) { t.repaint(); }
            public void focusLost(FocusEvent e) { t.repaint(); }
        });
    }

    static void fieldBg(Graphics g0, JComponent c, String icon) {
        Graphics2D g = g2(g0);
        int w = c.getWidth(), h = c.getHeight(), r = icon != null ? h : 28;
        g.setColor(WHITE); g.fillRoundRect(0, 0, w - 1, h - 1, r, r);
        boolean f = c.hasFocus();
        g.setColor(f ? NAVY : LINE); g.setStroke(new BasicStroke(f ? 1.8f : 1.2f));
        g.drawRoundRect(0, 0, w - 1, h - 1, r, r);
        if (icon != null) icon(g, icon, 15, (h - 18) / 2.0, 18, MUTED, false);
        g.dispose();
    }

    static void fieldHint(Graphics g0, JTextComponent c, String hint) {
        if (hint == null || !c.getText().isEmpty()) return;
        Graphics2D g = g2(g0);
        g.setFont(c.getFont()); g.setColor(new Color(0xA3ACB8));
        FontMetrics fm = g.getFontMetrics();
        g.drawString(hint, c.getInsets().left, (c.getHeight() - fm.getHeight()) / 2 + fm.getAscent());
        g.dispose();
    }

    static class RField extends JTextField {
        final String hint, icon;
        RField(String hint, String icon) { this.hint = hint; this.icon = icon; setupField(this, icon != null ? 44 : 16, 16); }
        protected void paintComponent(Graphics g) { fieldBg(g, this, icon); super.paintComponent(g); fieldHint(g, this, hint); }
    }

    static class RPass extends JPasswordField {
        final String hint; boolean shown;
        RPass(String hint) {
            this.hint = hint;
            setupField(this, 16, 64);
            addMouseListener(new MouseAdapter() {
                public void mouseClicked(MouseEvent e) {
                    if (e.getX() > getWidth() - 64) { shown = !shown; setEchoChar(shown ? (char) 0 : '\u2022'); repaint(); }
                }
            });
            addMouseMotionListener(new MouseMotionAdapter() {
                public void mouseMoved(MouseEvent e) { setCursor(e.getX() > getWidth() - 64 ? HAND : Cursor.getPredefinedCursor(Cursor.TEXT_CURSOR)); }
            });
        }
        protected void paintComponent(Graphics g0) {
            fieldBg(g0, this, null);
            super.paintComponent(g0);
            fieldHint(g0, this, hint);
            Graphics2D g = g2(g0);
            g.setFont(font(Font.BOLD, 12)); g.setColor(BLUE);
            String t = shown ? "Hide" : "Show";
            g.drawString(t, getWidth() - 16 - g.getFontMetrics().stringWidth(t), (getHeight() + g.getFontMetrics().getAscent() - g.getFontMetrics().getDescent()) / 2);
            g.dispose();
        }
    }

    static class Chip extends JComponent {
        final String text; final BooleanSupplier sel; final Runnable click; boolean hover; final int fs;
        Chip(String text, BooleanSupplier sel, Runnable click) { this(text, sel, click, 13); }
        Chip(String text, BooleanSupplier sel, Runnable click, int fs) {
            this.text = text; this.sel = sel; this.click = click; this.fs = fs;
            setFont(font(Font.BOLD, fs)); setCursor(HAND); setAlignmentX(0f);
            addMouseListener(new MouseAdapter() {
                public void mouseEntered(MouseEvent e) { hover = true; repaint(); }
                public void mouseExited(MouseEvent e) { hover = false; repaint(); }
                public void mouseClicked(MouseEvent e) {
                    if (Chip.this.click != null) Chip.this.click.run();
                    Container vp = SwingUtilities.getAncestorOfClass(JViewport.class, Chip.this);
                    (vp != null ? vp : Chip.this).repaint();
                }
            });
        }
        public Dimension getPreferredSize() {
            return new Dimension(getFontMetrics(getFont()).stringWidth(text) + 34, fs + 21);
        }
        public Dimension getMaximumSize() { return getPreferredSize(); }
        public Dimension getMinimumSize() { return getPreferredSize(); }
        protected void paintComponent(Graphics g0) {
            Graphics2D g = g2(g0);
            int w = getWidth(), h = getHeight();
            boolean s = sel.getAsBoolean();
            g.setColor(s ? NAVY : hover ? SKY : WHITE); g.fillRoundRect(0, 0, w - 1, h - 1, h, h);
            if (!s) { g.setColor(LINE); g.drawRoundRect(0, 0, w - 1, h - 1, h, h); }
            g.setFont(getFont()); g.setColor(s ? WHITE : TEXT);
            FontMetrics fm = g.getFontMetrics();
            g.drawString(text, (w - fm.stringWidth(text)) / 2, (h - fm.getHeight()) / 2 + fm.getAscent());
            g.dispose();
        }
    }

    static class IconBtn extends JComponent {
        final String icon; final int isz; final Runnable act; boolean hover;
        Supplier<Integer> badge; BooleanSupplier fill; Color color = TEXT;
        IconBtn(String icon, int isz, int box, Runnable act) {
            this.icon = icon; this.isz = isz; this.act = act;
            Dimension d = new Dimension(box, box);
            setPreferredSize(d); setMinimumSize(d); setMaximumSize(d); setCursor(HAND);
            addMouseListener(new MouseAdapter() {
                public void mouseEntered(MouseEvent e) { hover = true; repaint(); }
                public void mouseExited(MouseEvent e) { hover = false; repaint(); }
                public void mouseClicked(MouseEvent e) { if (IconBtn.this.act != null) IconBtn.this.act.run(); }
            });
        }
        IconBtn badge(Supplier<Integer> b) { badge = b; return this; }
        IconBtn fill(BooleanSupplier f) { fill = f; return this; }
        IconBtn color(Color c) { color = c; return this; }
        protected void paintComponent(Graphics g0) {
            Graphics2D g = g2(g0);
            int w = getWidth(), h = getHeight();
            if (hover) { g.setColor(SKY); g.fillOval(0, 0, w - 1, h - 1); }
            boolean f = fill != null && fill.getAsBoolean();
            icon(g, icon, (w - isz) / 2.0, (h - isz) / 2.0, isz, f && icon.equals("heart") ? ACCENT : color, f);
            int n = badge == null ? 0 : badge.get();
            if (n > 0) {
                String t = n > 99 ? "99+" : "" + n;
                g.setFont(font(Font.BOLD, 10));
                int bw = Math.max(16, g.getFontMetrics().stringWidth(t) + 8);
                g.setColor(ACCENT); g.fillRoundRect(w - bw - 1, 1, bw, 16, 16, 16);
                g.setColor(WHITE); g.drawString(t, w - bw - 1 + (bw - g.getFontMetrics().stringWidth(t)) / 2, 13);
            }
            g.dispose();
        }
    }

    static class Stepper extends Card {
        int v; final int min, max; final IntConsumer on; final JLabel num;
        Stepper(int v, int min, int max, IntConsumer on) {
            super(new FlowLayout(FlowLayout.CENTER, 2, 2), 20);
            this.v = v; this.min = min; this.max = max; this.on = on;
            num = new JLabel("" + v, SwingConstants.CENTER);
            num.setFont(font(Font.BOLD, 15)); num.setForeground(TEXT); num.setPreferredSize(new Dimension(30, 34));
            add(new IconBtn("minus", 16, 34, () -> set(this.v - 1)));
            add(num);
            add(new IconBtn("plus", 16, 34, () -> set(this.v + 1)));
            setAlignmentX(0f);
            Dimension d = getPreferredSize();
            setPreferredSize(d); setMaximumSize(d);
        }
        void set(int n) {
            n = Math.max(min, Math.min(max, n));
            if (n == v) return;
            v = n; num.setText("" + v); on.accept(v);
        }
    }

    static class Logo extends JComponent {
        final int size; final boolean light; final Runnable click;
        Logo(int size, boolean light, Runnable click) {
            this.size = size; this.light = light; this.click = click;
            if (click != null) setCursor(HAND);
            setAlignmentX(0f);
            addMouseListener(new MouseAdapter() { public void mouseClicked(MouseEvent e) { if (Logo.this.click != null) Logo.this.click.run(); } });
        }
        public Dimension getPreferredSize() {
            FontMetrics fm = getFontMetrics(font(Font.BOLD, (int) (size * 0.85)));
            return new Dimension(size + 8 + fm.stringWidth("BlueStar"), size + 4);
        }
        public Dimension getMaximumSize() { return getPreferredSize(); }
        protected void paintComponent(Graphics g0) { paintLogo(g0, 0, 2, size, light); }
    }

    static final Color LOGO = new Color(0x064BAE);

    /** The BlueStar logo: nested stars that alternate filled / empty. */
    static void paintMark(Graphics g0, double x, double y, double size, Color fg) {
        Graphics2D g = g2(g0);
        double R = size * 0.52, cx = x + size / 2, cy = y + (size - 1.809 * R) / 2 + R;
        double[] f = {1, 0.634, 0.436, 0.313, 0.209, 0.092};
        double sw = Math.max(0.9, R * 0.05);
        Path2D.Double p = new Path2D.Double(Path2D.WIND_EVEN_ODD);
        for (int i = 0; i < f.length; i++) {
            double ro = R * f[i] + (i % 2 == 0 ? -sw / 2 : sw / 2);
            p.append(star(cx, cy, ro, ro * 0.42, 5), false);
        }
        g.setColor(fg); g.fill(p);
        g.setStroke(new BasicStroke((float) sw, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(p);
        g.dispose();
    }

    static void paintLogo(Graphics g0, int x, int y, int size, boolean light) {
        paintMark(g0, x, y, size, light ? WHITE : LOGO);
        Graphics2D g = g2(g0);
        g.setFont(font(Font.BOLD, (int) (size * 0.85)));
        FontMetrics fm = g.getFontMetrics();
        int tx = x + size + 6, ty = y + (size - fm.getHeight()) / 2 + fm.getAscent();
        g.setColor(light ? WHITE : LOGO); g.drawString("Blue", tx, ty);
        g.setColor(light ? new Color(0xBFD3F2) : NAVY); g.drawString("Star", tx + fm.stringWidth("Blue"), ty);
        g.dispose();
    }

    static class LinkLabel extends JLabel {
        LinkLabel(String t, Runnable r) {
            super(t);
            setFont(font(Font.BOLD, 13)); setForeground(BLUE); setCursor(HAND);
            addMouseListener(new MouseAdapter() {
                public void mouseClicked(MouseEvent e) { r.run(); }
                public void mouseEntered(MouseEvent e) { setForeground(NAVY); }
                public void mouseExited(MouseEvent e) { setForeground(BLUE); }
            });
        }
    }

    static class Swatch extends JComponent {
        final Color c; final BooleanSupplier sel; final Runnable act; boolean hover;
        Swatch(Color c, BooleanSupplier sel, Runnable act) {
            this.c = c; this.sel = sel; this.act = act;
            Dimension d = new Dimension(38, 38);
            setPreferredSize(d); setMinimumSize(d); setMaximumSize(d); setCursor(HAND);
            addMouseListener(new MouseAdapter() {
                public void mouseClicked(MouseEvent e) { Swatch.this.act.run(); }
                public void mouseEntered(MouseEvent e) { hover = true; repaint(); }
                public void mouseExited(MouseEvent e) { hover = false; repaint(); }
            });
        }
        protected void paintComponent(Graphics g0) {
            Graphics2D g = g2(g0);
            if (sel.getAsBoolean()) { g.setColor(NAVY); g.setStroke(new BasicStroke(2f)); g.drawOval(1, 1, 35, 35); }
            else if (hover) { g.setColor(LINE); g.setStroke(new BasicStroke(2f)); g.drawOval(1, 1, 35, 35); }
            g.setColor(c); g.fillOval(6, 6, 26, 26);
            g.setColor(alpha(Color.BLACK, 40)); g.setStroke(new BasicStroke(1f)); g.drawOval(6, 6, 26, 26);
            g.dispose();
        }
    }

    static class ProductCard extends JComponent {
        final Product p; final Shell sh; boolean hover; final Rectangle heartR = new Rectangle();
        ProductCard(Shell sh, Product p) {
            this.sh = sh; this.p = p; setCursor(HAND);
            addMouseListener(new MouseAdapter() {
                public void mouseEntered(MouseEvent e) { hover = true; repaint(); }
                public void mouseExited(MouseEvent e) { hover = false; repaint(); }
                public void mouseClicked(MouseEvent e) {
                    if (heartR.contains(e.getPoint())) sh.toggleFav(p); else sh.product(p);
                }
            });
        }
        protected void paintComponent(Graphics g0) {
            Graphics2D g = g2(g0);
            int w = getWidth(), h = getHeight(), pad = 8, textH = 84, ih = h - textH - pad;
            g.setColor(WHITE); g.fillRoundRect(0, 0, w - 1, h - 1, 22, 22);
            g.setColor(hover ? alpha(NAVY, 110) : LINE); g.setStroke(new BasicStroke(hover ? 1.6f : 1.1f));
            g.drawRoundRect(0, 0, w - 1, h - 1, 22, 22);
            RoundRectangle2D box = new RoundRectangle2D.Double(pad, pad, w - 2 * pad, ih, 16, 16);
            g.setColor(ART_BG); g.fill(box);
            Graphics2D gc = (Graphics2D) g.create();
            gc.clip(box);
            art(gc, p, p.color(0), pad, pad, w - 2 * pad, ih);
            gc.dispose();
            // badge
            String b = p.sale() ? "-" + p.pct() + "%" : p.badge;
            if (!b.isEmpty()) {
                g.setFont(font(Font.BOLD, 11));
                int bw = g.getFontMetrics().stringWidth(b) + 18;
                g.setColor(p.sale() ? ACCENT : NAVY); g.fillRoundRect(pad + 8, pad + 8, bw, 22, 22, 22);
                g.setColor(WHITE); g.drawString(b, pad + 17, pad + 23);
            }
            // heart
            int hs = 32, hx = w - pad - hs - 8, hy = pad + 8;
            heartR.setBounds(hx - 4, hy - 4, hs + 8, hs + 8);
            boolean fav = sh.isFav(p);
            g.setColor(alpha(WHITE, 240)); g.fillOval(hx, hy, hs, hs);
            icon(g, "heart", hx + 8, hy + 8, 16, fav ? ACCENT : TEXT, fav);
            // text
            int ty = pad + ih + 24;
            g.setFont(font(Font.BOLD, 14)); g.setColor(TEXT);
            g.drawString(fit(p.name, g.getFontMetrics(), w - 2 * pad - 8), pad + 6, ty);
            icon(g, "star", pad + 5, ty + 8, 14, STAR, true);
            g.setFont(font(Font.BOLD, 12)); g.setColor(TEXT);
            String r = String.format(Locale.US, "%.1f", p.rating);
            g.drawString(r, pad + 22, ty + 20);
            g.setFont(font(Font.PLAIN, 12)); g.setColor(MUTED);
            g.drawString("(" + p.reviews + ")", pad + 26 + g.getFontMetrics(font(Font.BOLD, 12)).stringWidth(r), ty + 20);
            g.setFont(font(Font.BOLD, 16)); g.setColor(NAVY);
            g.drawString(money(p.price), pad + 6, ty + 42);
            if (p.sale()) {
                int px = pad + 12 + g.getFontMetrics().stringWidth(money(p.price));
                g.setFont(font(Font.PLAIN, 12)); g.setColor(MUTED);
                String o = money(p.oldPrice);
                g.drawString(o, px, ty + 42);
                g.drawLine(px, ty + 38, px + g.getFontMetrics().stringWidth(o), ty + 38);
            }
            g.dispose();
        }
    }

    static class NavItem extends JComponent {
        final String icon, text; final BooleanSupplier sel; final Runnable act; Supplier<Integer> badge;
        NavItem(String icon, String text, BooleanSupplier sel, Runnable act) {
            this.icon = icon; this.text = text; this.sel = sel; this.act = act;
            setCursor(HAND);
            addMouseListener(new MouseAdapter() { public void mouseClicked(MouseEvent e) { NavItem.this.act.run(); } });
        }
        protected void paintComponent(Graphics g0) {
            Graphics2D g = g2(g0);
            int w = getWidth();
            boolean s = sel.getAsBoolean();
            Color c = s ? NAVY : MUTED;
            if (s) { g.setColor(SKY); g.fillRoundRect(w / 2 - 26, 6, 52, 30, 30, 30); }
            icon(g, icon, w / 2.0 - 11, 10, 22, c, s && !icon.equals("bag"));
            g.setFont(font(s ? Font.BOLD : Font.PLAIN, 11)); g.setColor(c);
            g.drawString(text, (w - g.getFontMetrics().stringWidth(text)) / 2, 51);
            int n = badge == null ? 0 : badge.get();
            if (n > 0) {
                g.setColor(ACCENT); g.fillOval(w / 2 + 6, 5, 16, 16);
                g.setColor(WHITE); g.setFont(font(Font.BOLD, 10));
                String t = "" + Math.min(n, 99);
                g.drawString(t, w / 2 + 14 - g.getFontMetrics().stringWidth(t) / 2, 17);
            }
            g.dispose();
        }
    }

    /** Rounded colored banner with garments drawn on the right. Children are laid out on the left. */
    static class Banner extends JPanel {
        final Color c1, c2; final String[] icons; final Color[] cols; final boolean small;
        Banner(Color c1, Color c2, String[] icons, Color[] cols, boolean small) {
            this.c1 = c1; this.c2 = c2; this.icons = icons; this.cols = cols; this.small = small;
            setOpaque(false);
            setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        }
        protected void paintComponent(Graphics g0) {
            Graphics2D g = g2(g0);
            int w = getWidth(), h = getHeight();
            RoundRectangle2D rr = new RoundRectangle2D.Double(0, 0, w, h, 32, 32);
            g.setPaint(new GradientPaint(0, 0, c1, w, h, c2)); g.fill(rr);
            g.clip(rr);
            g.setColor(new Color(255, 255, 255, 18)); g.fillOval(w - (int) (h * 1.1), -(int) (h * 0.35), (int) (h * 1.3), (int) (h * 1.3));
            g.setColor(new Color(255, 255, 255, 12)); g.fillOval(-(int) (h * 0.3), (int) (h * 0.6), (int) (h * 0.8), (int) (h * 0.8));
            double s = small ? Math.min(h * 0.80, w * 0.42) : Math.min(h * 0.92, w * 0.36);
            if (icons.length > 1 && !small) garment(g, icons[1], cols[1], w - s * 1.78 - 6, h - s * 0.98, s * 0.86);
            garment(g, icons[0], cols[0], w - s * 1.02 - (small ? 8 : 26), h - s * 1.06, s);
            g.dispose();
        }
    }

    static class Feature extends JComponent {
        final String icon, title, sub;
        Feature(String icon, String title, String sub) {
            this.icon = icon; this.title = title; this.sub = sub;
            setPreferredSize(new Dimension(100, 92));
        }
        protected void paintComponent(Graphics g0) {
            Graphics2D g = g2(g0);
            int w = getWidth(), h = getHeight();
            g.setColor(WHITE); g.fillRoundRect(0, 0, w - 1, h - 1, 22, 22);
            g.setColor(LINE); g.drawRoundRect(0, 0, w - 1, h - 1, 22, 22);
            g.setColor(SKY); g.fillOval(w / 2 - 17, 10, 34, 34);
            icon(g, icon, w / 2.0 - 10, 20, 20, BLUE, false);
            g.setFont(font(Font.BOLD, 12)); g.setColor(TEXT);
            FontMetrics fm = g.getFontMetrics();
            g.drawString(fit(title, fm, w - 8), (w - Math.min(fm.stringWidth(title), w - 8)) / 2, 62);
            g.setFont(font(Font.PLAIN, 11)); g.setColor(MUTED);
            fm = g.getFontMetrics();
            g.drawString(fit(sub, fm, w - 8), (w - Math.min(fm.stringWidth(sub), w - 8)) / 2, 78);
            g.dispose();
        }
    }

    static class CatTile extends JComponent {
        final String name, icon; final Color c; final Runnable act; boolean hover;
        CatTile(String name, String icon, Color c, Runnable act) {
            this.name = name; this.icon = icon; this.c = c; this.act = act;
            setCursor(HAND);
            addMouseListener(new MouseAdapter() {
                public void mouseClicked(MouseEvent e) { CatTile.this.act.run(); }
                public void mouseEntered(MouseEvent e) { hover = true; repaint(); }
                public void mouseExited(MouseEvent e) { hover = false; repaint(); }
            });
        }
        protected void paintComponent(Graphics g0) {
            Graphics2D g = g2(g0);
            int w = getWidth(), h = getHeight();
            g.setColor(hover ? SKY : WHITE); g.fillRoundRect(0, 0, w - 1, h - 1, 22, 22);
            g.setColor(hover ? alpha(NAVY, 90) : LINE); g.drawRoundRect(0, 0, w - 1, h - 1, 22, 22);
            double s = Math.min(h - 38, w - 16) * 1.0;
            garment(g, icon, c, (w - s) / 2, 6, s);
            g.setFont(font(Font.BOLD, 12)); g.setColor(TEXT);
            FontMetrics fm = g.getFontMetrics();
            String t = fit(name, fm, w - 6);
            g.drawString(t, (w - fm.stringWidth(t)) / 2, h - 12);
            g.dispose();
        }
    }

    // =====================================================================
    //  AUTH SCREEN  (log in / create account)
    // =====================================================================
    static class Brand extends JPanel {
        Brand() { setOpaque(false); }
        protected void paintComponent(Graphics g0) {
            Graphics2D g = g2(g0);
            int w = getWidth(), h = getHeight();
            g.setPaint(new GradientPaint(0, 0, NAVY, w, h, new Color(0x2E4F7D))); g.fillRect(0, 0, w, h);
            g.setColor(new Color(255, 255, 255, 14)); g.fillOval(w - (int) (w * 0.7), -(int) (h * 0.12), (int) (w * 0.9), (int) (w * 0.9));
            g.setColor(new Color(255, 255, 255, 10)); g.fillOval(-(int) (w * 0.25), (int) (h * 0.62), (int) (w * 0.7), (int) (w * 0.7));
            paintMark(g, w * 0.30, -h * 0.04, w * 0.85, new Color(255, 255, 255, 14));
            paintLogo(g, 48, 44, 38, true);
            int hs = Math.max(26, Math.min(52, w / 11));
            g.setFont(font(Font.BOLD, hs)); g.setColor(WHITE);
            int y = (int) (h * 0.30);
            g.drawString("Dress sharp.", 48, y);
            g.drawString("Live easy.", 48, y + (int) (hs * 1.2));
            g.setFont(font(Font.PLAIN, 16)); g.setColor(new Color(255, 255, 255, 200));
            g.drawString("Hoodies, jackets, suits, shoes and more", 48, y + (int) (hs * 1.2) + 40);
            g.drawString("for every day of the week.", 48, y + (int) (hs * 1.2) + 64);
            double s = Math.min(w * 0.50, h * 0.34);
            garment(g, "jacket", new Color(0x6F7A57), w - s * 1.85, h - s * 1.28, s * 0.9);
            garment(g, "hoodie", new Color(0xE9E0D0), w - s * 1.15, h - s * 1.42, s * 1.12);
            g.setFont(font(Font.BOLD, 13)); g.setColor(new Color(255, 255, 255, 220));
            String[] pts = {"Free shipping over $100", "30-day easy returns", "New drops every week"};
            for (int i = 0; i < pts.length; i++) {
                g.setColor(ACCENT); g.fillOval(48, h - 112 + i * 26 + 1, 9, 9);
                g.setColor(new Color(255, 255, 255, 225)); g.drawString(pts[i], 66, h - 103 + i * 26 + 3);
            }
            g.dispose();
        }
    }

    static class AuthPanel extends JPanel {
        final Shell sh; final Brand brand = new Brand(); final JScrollPane sp = scroller(null);
        boolean signup, lastWide = true; String note = "";

        AuthPanel(Shell sh) {
            super(new BorderLayout());
            this.sh = sh;
            setBackground(WHITE);
            sp.getViewport().setBackground(WHITE);
            add(brand, BorderLayout.WEST);
            add(sp, BorderLayout.CENTER);
            addComponentListener(new ComponentAdapter() {
                public void componentResized(ComponentEvent e) { adjust(); }
            });
            adjust();
        }

        void adjust() {
            boolean wide = getWidth() >= 820 || getWidth() == 0;
            brand.setVisible(wide);
            brand.setPreferredSize(new Dimension(Math.max(300, getWidth() * 44 / 100), 10));
            if (wide != lastWide || sp.getViewport().getView() == null) { lastWide = wide; rebuild(); }
            revalidate();
        }

        void reset(String note) { this.note = note == null ? "" : note; signup = false; rebuild(); }

        void rebuild() {
            boolean wide = brand.isVisible();
            JPanel f = vbox();
            if (!wide) { f.add(new Logo(30, false, null)); f.add(gap(26)); }
            f.add(label(signup ? "Create your account" : "Welcome back", Font.BOLD, 28, NAVY));
            f.add(gap(6));
            f.add(label(signup ? "Join BlueStar. Use code BLUE10 for 10% off." : "Log in to continue shopping.", Font.PLAIN, 14, MUTED));
            if (!note.isEmpty()) { f.add(gap(10)); f.add(label(note, Font.BOLD, 13, ACCENT)); }
            f.add(gap(22));

            Card tabs = new Card(new GridLayout(1, 2, 4, 0), 24);
            tabs.bg = SKY; tabs.border = null; tabs.setBorder(new EmptyBorder(4, 4, 4, 4)); tabs.setAlignmentX(0f);
            tabs.add(new Chip("Log in", () -> !signup, () -> { signup = false; rebuild(); }, 14));
            tabs.add(new Chip("Sign up", () -> signup, () -> { signup = true; rebuild(); }, 14));
            f.add(fixH(tabs));
            f.add(gap(18));

            RField nameF = new RField("Your full name", null), emailF = new RField("you@example.com", null), phoneF = new RField("Optional", null);
            RPass passF = new RPass(signup ? "At least 6 characters" : "Your password"), pass2F = new RPass("Repeat password");
            JLabel err = label(" ", Font.BOLD, 13, DANGER);

            if (signup) { addField(f, "Full name", nameF); }
            addField(f, "Email", emailF);
            if (signup) addField(f, "Phone", phoneF);
            addField(f, "Password", passF);
            if (signup) addField(f, "Confirm password", pass2F);
            f.add(gap(4));
            f.add(err);
            f.add(gap(10));

            Runnable submit = () -> {
                String pw = new String(passF.getPassword());
                if (signup) {
                    if (!pw.equals(new String(pass2F.getPassword()))) { err.setText("Passwords do not match."); return; }
                    String e = sh.store.register(nameF.getText(), emailF.getText(), phoneF.getText(), pw);
                    if (e != null) { err.setText(e); return; }
                }
                User u = sh.store.login(emailF.getText(), pw);
                if (u == null) { err.setText("Wrong email or password."); return; }
                sh.loggedIn(u);
            };
            RButton go = stretch(new RButton(signup ? "Create account" : "Log in", RButton.Kind.PRIMARY));
            go.addActionListener(e -> submit.run());
            for (JTextField t : new JTextField[]{emailF, nameF, phoneF, passF, pass2F}) t.addActionListener(e -> submit.run());
            f.add(go);
            f.add(gap(10));
            RButton guest = stretch(new RButton("Continue as guest", RButton.Kind.OUTLINE));
            guest.addActionListener(e -> sh.guest());
            f.add(guest);
            if (!signup) {
                f.add(gap(16));
                f.add(label("Demo account: demo@bluestar.com / demo123", Font.PLAIN, 12, MUTED));
            }
            sp.setViewportView(new Page(f, 420, 24, 28, true, WHITE));
            sp.getViewport().setViewPosition(new Point(0, 0));
            SwingUtilities.invokeLater(() -> (signup ? nameF : emailF).requestFocusInWindow());
        }

        void addField(JPanel f, String title, JComponent field) {
            f.add(label(title, Font.BOLD, 12, TEXT));
            f.add(gap(6));
            field.setAlignmentX(0f);
            f.add(fixH(field));
            f.add(gap(12));
        }
    }

    // =====================================================================
    //  SHELL  (the whole shop)
    // =====================================================================
    static final String[][] CATS = {
            {"Hoodies", "hoodie", "#44648F"}, {"T-Shirts", "tee", "#7FA0C8"}, {"Shirts", "shirt", "#A9C5E6"},
            {"Knitwear", "sweater", "#B9776A"}, {"Jackets", "jacket", "#6F7A57"}, {"Pants", "pants", "#C2AE86"},
            {"Jeans", "jeans", "#34507A"}, {"Shorts", "shorts", "#5E8F9B"}, {"Suits", "suit", "#3C424C"},
            {"Sportswear", "track", "#2B3F66"}, {"Shoes", "sneaker", "#F2F2EF"}, {"Accessories", "cap", "#D9C7A6"}};

    static class Shell extends JPanel {
        final JFrame frame; final Store store = new Store();
        final CardLayout cards = new CardLayout();
        final AuthPanel auth; final JPanel main = new JPanel(new BorderLayout());
        final JPanel headerHolder = new JPanel(new BorderLayout()), navHolder = new JPanel(new BorderLayout());
        final JScrollPane scroll = scroller(null);
        final Timer resizeTimer;
        User user; boolean inMain, lastCompact; int lastCols;
        String page = "home", shopCat = "All", shopQuery = "", shopSort = "Featured", promo = "";
        Runnable renderer, afterLogin, backTo;
        RField searchField; JComponent toastBox;

        Shell(JFrame frame) {
            this.frame = frame;
            setLayout(cards);
            setBackground(BG);
            auth = new AuthPanel(this);
            main.setBackground(BG);
            headerHolder.setOpaque(false); navHolder.setOpaque(false);
            main.add(headerHolder, BorderLayout.NORTH);
            main.add(scroll, BorderLayout.CENTER);
            main.add(navHolder, BorderLayout.SOUTH);
            add(auth, "auth");
            add(main, "main");
            cards.show(this, "auth");
            resizeTimer = new Timer(90, e -> relayoutIfNeeded());
            resizeTimer.setRepeats(false);
            addComponentListener(new ComponentAdapter() {
                public void componentResized(ComponentEvent e) { resizeTimer.restart(); }
            });
        }

        // ---------- sizing
        int width() { return getWidth() > 0 ? getWidth() : frame.getWidth(); }
        boolean compact() { return width() < 760; }
        int pad() { return compact() ? 14 : 28; }
        int viewW() { int w = scroll.getViewport().getWidth(); return w > 0 ? w : width(); }
        int innerW() { return Math.min(1180, viewW() - 2 * pad()); }
        int gutter() { return compact() ? 10 : 16; }
        int gridCols() { return compact() ? 2 : Math.max(2, Math.min(5, (innerW() + gutter()) / (232 + gutter()))); }
        int cardW(int cols) { return (innerW() - gutter() * (cols - 1)) / cols; }
        int cardH(int cols) { return (int) ((cardW(cols) - 16) * 0.98) + 16 + 84; }

        void relayoutIfNeeded() {
            if (!inMain) return;
            boolean c = compact(); int cols = gridCols();
            boolean chrome = c != lastCompact, content = chrome || cols != lastCols;
            lastCompact = c; lastCols = cols;
            if (chrome) buildChrome();
            if (content && renderer != null) {
                Point pos = scroll.getViewport().getViewPosition();
                renderer.run();
                SwingUtilities.invokeLater(() -> scroll.getViewport().setViewPosition(pos));
            }
        }

        // ---------- session
        String key() { return user == null ? "" : user.email; }
        List<CartItem> cart() { return store.cart(key()); }
        int cartCount() { int n = 0; for (CartItem c : cart()) n += c.qty; return n; }
        boolean isFav(Product p) { return store.favs(key()).contains(p.id); }

        void toggleFav(Product p) {
            boolean added = store.toggleFav(key(), p.id);
            toast(added ? "Added to favorites" : "Removed from favorites");
            if (page.equals("fav")) favorites(); else repaint();
        }

        void showAuth(String note, Runnable after) {
            afterLogin = after; inMain = false;
            auth.reset(note);
            cards.show(this, "auth");
        }

        void loggedIn(User u) {
            List<CartItem> g = new ArrayList<>(store.cart(""));
            user = u;
            for (CartItem c : g) store.addToCart(u.email, c.p, c.size, c.color, c.qty);
            store.cart("").clear();
            Set<Integer> gf = new LinkedHashSet<>(store.favs(""));
            for (int id : gf) store.favs(u.email).add(id);
            store.favs("").clear(); store.saveFavs();
            enterMain();
            Runnable a = afterLogin; afterLogin = null;
            if (a != null) a.run(); else home();
            toast("Welcome, " + u.name.split(" ")[0] + "!");
        }

        void guest() {
            user = null;
            enterMain();
            afterLogin = null;
            home();
        }

        void logout() { user = null; promo = ""; showAuth("", null); }

        void enterMain() {
            cards.show(this, "main");
            inMain = true;
            lastCompact = compact(); lastCols = gridCols();
            buildChrome();
        }

        // ---------- header / nav
        void buildChrome() {
            headerHolder.removeAll(); navHolder.removeAll();
            if (lastCompact) { headerHolder.add(mobileHeader()); navHolder.add(bottomNav()); }
            else headerHolder.add(desktopHeader());
            headerHolder.revalidate(); navHolder.revalidate(); main.repaint();
        }

        RField makeSearch() {
            RField f = new RField("Search hoodies, jackets, sets...", "search");
            f.setText(shopQuery);
            f.addActionListener(e -> { shopQuery = f.getText().trim(); shopCat = "All"; shop(); });
            searchField = f;
            return f;
        }

        JComponent desktopHeader() {
            JPanel h = new JPanel(new BorderLayout(20, 0));
            h.setBackground(WHITE);
            h.setBorder(javax.swing.BorderFactory.createCompoundBorder(
                    javax.swing.BorderFactory.createMatteBorder(0, 0, 1, 0, LINE), new EmptyBorder(14, 28, 14, 28)));
            JPanel west = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0)); west.setOpaque(false);
            west.add(new Logo(30, false, this::home));
            west.add(Box.createHorizontalStrut(18));
            west.add(new Chip("Home", () -> page.equals("home"), this::home, 14));
            west.add(new Chip("Shop", () -> page.equals("shop"), () -> { shopCat = "All"; shopQuery = ""; shop(); }, 14));
            west.add(new Chip("Favorites", () -> page.equals("fav"), this::favorites, 14));
            h.add(west, BorderLayout.WEST);
            JPanel mid = new JPanel(new CenterLayout(520, 0, 0, true)); mid.setOpaque(false);
            RField s = makeSearch(); s.setPreferredSize(new Dimension(300, 44));
            mid.add(s);
            h.add(mid, BorderLayout.CENTER);
            JPanel east = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0)); east.setOpaque(false);
            east.add(new IconBtn("bag", 24, 44, this::cartPage).badge(this::cartCount));
            if (user == null) {
                east.add(Box.createHorizontalStrut(6));
                east.add(new RButton("Log in", RButton.Kind.PRIMARY).small().withAction(() -> showAuth("", null)));
            } else east.add(new IconBtn("user", 24, 44, this::profile));
            h.add(east, BorderLayout.EAST);
            return h;
        }

        JComponent mobileHeader() {
            JPanel h = new JPanel();
            h.setLayout(new BoxLayout(h, BoxLayout.Y_AXIS));
            h.setBackground(WHITE);
            h.setBorder(javax.swing.BorderFactory.createCompoundBorder(
                    javax.swing.BorderFactory.createMatteBorder(0, 0, 1, 0, LINE), new EmptyBorder(10, 14, 12, 14)));
            JPanel row = new JPanel(new BorderLayout()); row.setOpaque(false);
            row.add(new Logo(28, false, this::home), BorderLayout.WEST);
            JPanel east = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0)); east.setOpaque(false);
            if (user == null) east.add(new RButton("Log in", RButton.Kind.LIGHT).small().withAction(() -> showAuth("", null)));
            east.add(new IconBtn("bag", 24, 42, this::cartPage).badge(this::cartCount));
            row.add(east, BorderLayout.EAST);
            row.setAlignmentX(0f);
            h.add(row);
            h.add(gap(8));
            RField s = makeSearch(); s.setAlignmentX(0f);
            h.add(fixH(s));
            return h;
        }

        JComponent bottomNav() {
            JPanel n = new JPanel(new GridLayout(1, 5));
            n.setBackground(WHITE);
            n.setBorder(javax.swing.BorderFactory.createMatteBorder(1, 0, 0, 0, LINE));
            n.setPreferredSize(new Dimension(100, 60));
            n.add(new NavItem("home", "Home", () -> page.equals("home"), this::home));
            n.add(new NavItem("grid", "Shop", () -> page.equals("shop"), () -> { shopCat = "All"; shopQuery = ""; shop(); }));
            n.add(new NavItem("heart", "Favorites", () -> page.equals("fav"), this::favorites));
            NavItem cart = new NavItem("bag", "Cart", () -> page.equals("cart"), this::cartPage);
            cart.badge = this::cartCount;
            n.add(cart);
            n.add(new NavItem("user", "Profile", () -> page.equals("profile"), this::profile));
            return n;
        }

        // ---------- page plumbing
        void showPage(JComponent inner) {
            Page pg = new Page(inner, 1180, pad(), compact() ? 14 : 22, false, BG);
            scroll.setViewportView(pg);
            scroll.getViewport().setViewPosition(new Point(0, 0));
            main.repaint();
        }

        void toast(String msg) {
            JRootPane rp = getRootPane();
            if (rp == null) return;
            JLayeredPane lp = rp.getLayeredPane();
            if (toastBox != null) lp.remove(toastBox);
            JLabel l = new JLabel(msg, SwingConstants.CENTER) {
                protected void paintComponent(Graphics g0) {
                    Graphics2D g = g2(g0);
                    g.setColor(alpha(NAVY, 240)); g.fillRoundRect(0, 0, getWidth(), getHeight(), getHeight(), getHeight());
                    g.dispose();
                    super.paintComponent(g0);
                }
            };
            l.setOpaque(false); l.setForeground(WHITE); l.setFont(font(Font.BOLD, 13));
            l.setBorder(new EmptyBorder(11, 22, 11, 22));
            Dimension d = l.getPreferredSize();
            l.setBounds((lp.getWidth() - d.width) / 2, lp.getHeight() - d.height - (compact() ? 82 : 36), d.width, d.height);
            lp.add(l, JLayeredPane.POPUP_LAYER);
            toastBox = l;
            lp.repaint();
            Timer t = new Timer(1800, e -> { lp.remove(l); lp.repaint(); if (toastBox == l) toastBox = null; });
            t.setRepeats(false); t.start();
        }

        JComponent wrapRow(List<? extends JComponent> items, int maxW, int hgap, int vgap) {
            JPanel col = vbox(); JPanel row = null; int used = 0;
            for (JComponent it : items) {
                int w = it.getPreferredSize().width;
                if (row == null || used + w > maxW) {
                    row = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0)); row.setOpaque(false); row.setAlignmentX(0f);
                    col.add(row); col.add(gap(vgap)); used = 0;
                }
                row.add(it); row.add(Box.createHorizontalStrut(hgap)); used += w + hgap;
            }
            for (Component c : col.getComponents()) if (c instanceof JPanel) fixH((JPanel) c);
            return col;
        }

        JComponent head(String title, String link, Runnable act) {
            JPanel p = new JPanel(new BorderLayout()); p.setOpaque(false); p.setAlignmentX(0f);
            p.add(label(title, Font.BOLD, compact() ? 18 : 22, TEXT), BorderLayout.WEST);
            if (link != null) p.add(new LinkLabel(link, act), BorderLayout.EAST);
            return fixH(p);
        }

        JComponent grid(List<Product> ps, int cols) {
            int cw = cardW(cols), ch = cardH(cols);
            JPanel g = new JPanel(new GridLayout(0, cols, gutter(), gutter())); g.setOpaque(false); g.setAlignmentX(0f);
            for (Product p : ps) {
                ProductCard pc = new ProductCard(this, p);
                pc.setPreferredSize(new Dimension(cw, ch));
                g.add(pc);
            }
            return g;
        }

        JComponent emptyState(String title, String sub, String btn, Runnable act) {
            Card c = new Card(new BorderLayout(), 24);
            JPanel in = vbox(); in.setBorder(new EmptyBorder(44, 20, 44, 20));
            JLabel t = label(title, Font.BOLD, 20, TEXT), s = label(sub, Font.PLAIN, 14, MUTED);
            t.setAlignmentX(0.5f); s.setAlignmentX(0.5f);
            JComponent ic = new JComponent() {
                protected void paintComponent(Graphics g0) {
                    Graphics2D g = g2(g0);
                    g.setColor(SKY); g.fillOval(getWidth() / 2 - 36, 0, 72, 72);
                    icon(g, title.contains("favorite") ? "heart" : "bag", getWidth() / 2.0 - 16, 20, 32, BLUE, false);
                    g.dispose();
                }
            };
            ic.setPreferredSize(new Dimension(80, 76)); ic.setMaximumSize(new Dimension(Integer.MAX_VALUE, 76)); ic.setAlignmentX(0.5f);
            RButton b = new RButton(btn, RButton.Kind.PRIMARY); b.setAlignmentX(0.5f); b.addActionListener(e -> act.run());
            in.add(ic); in.add(gap(14)); in.add(t); in.add(gap(6)); in.add(s); in.add(gap(20)); in.add(b);
            c.add(in);
            return left(c);
        }

        // ---------- HOME
        void home() {
            page = "home"; renderer = this::home;
            boolean c = compact(); int cols = gridCols(), iw = innerW();
            JPanel y = vbox();

            Banner hero = new Banner(NAVY, new Color(0x4C76A8), new String[]{"hoodie", "jacket"},
                    new Color[]{new Color(0xE9E0D0), new Color(0x6F7A57)}, c);
            hero.setBorder(new EmptyBorder(c ? 18 : 30, c ? 20 : 48, c ? 18 : 30, 20));
            hero.add(Box.createVerticalGlue());
            hero.add(label("NEW SEASON COLLECTION", Font.BOLD, 12, ACCENT));
            hero.add(gap(8));
            JLabel title = new JLabel("<html>Dress sharp.<br>Live easy.</html>");
            title.setFont(font(Font.BOLD, c ? 28 : 50)); title.setForeground(WHITE); title.setAlignmentX(0f);
            hero.add(title);
            hero.add(gap(10));
            hero.add(html("Hoodies, jackets, suits, shoes and more for every day of the week.", (int) (iw * (c ? 0.46 : 0.31)), c ? 12 : 16, new Color(255, 255, 255, 215)));
            hero.add(gap(c ? 14 : 22));
            RButton shop = new RButton("Shop Now  " + ARROW, RButton.Kind.ACCENT);
            if (c) shop.small();
            shop.setAlignmentX(0f); shop.addActionListener(e -> { shopCat = "All"; shopQuery = ""; shop(); });
            hero.add(shop);
            hero.add(Box.createVerticalGlue());
            hero.setPreferredSize(new Dimension(100, c ? 262 : 370));
            hero.setMaximumSize(new Dimension(Integer.MAX_VALUE, c ? 262 : 370));
            hero.setAlignmentX(0f);
            y.add(hero);
            y.add(gap(c ? 12 : 18));

            JPanel feats = new JPanel(new GridLayout(1, 3, gutter(), 0)); feats.setOpaque(false); feats.setAlignmentX(0f);
            feats.add(new Feature("leaf", "Premium", "Soft & durable"));
            feats.add(new Feature("layers", "Modern Fits", "For every body"));
            feats.add(new Feature("truck", "Free Shipping", "Orders over $100"));
            y.add(fixH(feats));
            y.add(gap(c ? 22 : 34));

            y.add(head("Shop by category", null, null));
            y.add(gap(12));
            int tc = c ? 4 : 6;
            JPanel tiles = new JPanel(new GridLayout(0, tc, gutter(), gutter())); tiles.setOpaque(false); tiles.setAlignmentX(0f);
            int th = c ? 92 : 108;
            for (String[] ct : CATS) {
                CatTile t = new CatTile(ct[0], ct[1], Color.decode(ct[2]), () -> { shopCat = ct[0]; shopQuery = ""; shop(); });
                t.setPreferredSize(new Dimension(80, th));
                tiles.add(t);
            }
            y.add(tiles);
            y.add(gap(c ? 26 : 38));

            int n = c ? 4 : cols;
            y.add(head("New Arrivals", "See all", () -> { shopCat = "New"; shopQuery = ""; shop(); }));
            y.add(gap(12));
            List<Product> fresh = new ArrayList<>();
            for (Product p : store.products) if (p.badge.equals("NEW") && fresh.size() < n) fresh.add(p);
            y.add(grid(fresh, cols));
            y.add(gap(c ? 26 : 38));

            Banner sale = new Banner(new Color(0xF4915F), new Color(0xE2683F), new String[]{"jacket", "suit"},
                    new Color[]{new Color(0x24385E), new Color(0x3C424C)}, c);
            sale.setBorder(new EmptyBorder(c ? 16 : 26, c ? 20 : 48, c ? 16 : 26, 20));
            sale.add(Box.createVerticalGlue());
            sale.add(label("WINTER SALE", Font.BOLD, 12, NAVY));
            sale.add(gap(6));
            JLabel st = new JLabel("<html>Up to 40% off</html>");
            st.setFont(font(Font.BOLD, c ? 24 : 38)); st.setForeground(WHITE); st.setAlignmentX(0f);
            sale.add(st);
            sale.add(gap(6));
            sale.add(html("Jackets, suits, shoes and more. Limited time.", (int) (iw * (c ? 0.46 : 0.36)), c ? 12 : 15, new Color(255, 255, 255, 230)));
            sale.add(gap(c ? 12 : 18));
            RButton sb = new RButton("Shop Sale", RButton.Kind.PRIMARY);
            if (c) sb.small();
            sb.setAlignmentX(0f); sb.addActionListener(e -> { shopCat = "Sale"; shopQuery = ""; shop(); });
            sale.add(sb);
            sale.add(Box.createVerticalGlue());
            sale.setPreferredSize(new Dimension(100, c ? 200 : 240));
            sale.setMaximumSize(new Dimension(Integer.MAX_VALUE, c ? 200 : 240));
            sale.setAlignmentX(0f);
            y.add(sale);
            y.add(gap(c ? 26 : 38));

            y.add(head("Best Sellers", "See all", () -> { shopCat = "All"; shopQuery = ""; shopSort = "Top rated"; shop(); }));
            y.add(gap(12));
            List<Product> best = new ArrayList<>(store.products);
            best.sort((a, b) -> b.reviews - a.reviews);
            y.add(grid(new ArrayList<>(best.subList(0, Math.min(n, best.size()))), cols));
            y.add(gap(34));
            JLabel foot = label("BlueStar  |  Men's fashion  |  Free shipping over $100", Font.PLAIN, 12, MUTED);
            y.add(foot);
            showPage(y);
        }

        // ---------- SHOP
        List<Product> filtered() {
            List<Product> r = new ArrayList<>();
            String q = shopQuery.toLowerCase();
            for (Product p : store.products) {
                boolean ok;
                switch (shopCat) {
                    case "All": ok = true; break;
                    case "New": ok = p.badge.equals("NEW"); break;
                    case "Sale": ok = p.sale(); break;
                    default: ok = p.category.equals(shopCat);
                }
                if (ok && !q.isEmpty())
                    ok = (p.name + " " + p.category + " " + p.icon + " " + p.desc).toLowerCase().contains(q);
                if (ok) r.add(p);
            }
            switch (shopSort) {
                case "Price: Low": r.sort((a, b) -> Double.compare(a.price, b.price)); break;
                case "Price: High": r.sort((a, b) -> Double.compare(b.price, a.price)); break;
                case "Top rated": r.sort((a, b) -> Double.compare(b.rating, a.rating)); break;
                default: break;
            }
            return r;
        }

        void shop() {
            page = "shop"; renderer = this::shop;
            if (searchField != null && !searchField.getText().equals(shopQuery)) searchField.setText(shopQuery);
            boolean c = compact(); int cols = gridCols(), iw = innerW();
            JPanel y = vbox();
            List<Product> ps = filtered();
            String t = !shopQuery.isEmpty() ? "Results for \"" + shopQuery + "\"" : shopCat.equals("All") ? "All products" : shopCat;
            y.add(label(t, Font.BOLD, c ? 24 : 30, TEXT));
            y.add(gap(4));
            y.add(label(ps.size() + (ps.size() == 1 ? " item" : " items"), Font.PLAIN, 13, MUTED));
            y.add(gap(14));

            List<JComponent> chips = new ArrayList<>();
            List<String> names = new ArrayList<>(Arrays.asList("All", "New", "Sale"));
            for (String[] ct : CATS) names.add(ct[0]);
            for (String n : names) chips.add(new Chip(n, () -> shopCat.equals(n), () -> { shopCat = n; shop(); }));
            y.add(wrapRow(chips, iw, 8, 8));
            y.add(gap(6));

            List<JComponent> sorts = new ArrayList<>();
            JLabel sl = label("Sort by", Font.BOLD, 12, MUTED); sl.setBorder(new EmptyBorder(0, 2, 0, 10));
            sorts.add(sl);
            for (String s : new String[]{"Featured", "Price: Low", "Price: High", "Top rated"})
                sorts.add(new Chip(s, () -> shopSort.equals(s), () -> { shopSort = s; shop(); }, 12));
            y.add(wrapRow(sorts, iw, 6, 6));
            y.add(gap(16));

            if (ps.isEmpty())
                y.add(emptyState("No products found", "Try another category or a different search.", "Show all products",
                        () -> { shopCat = "All"; shopQuery = ""; shop(); }));
            else y.add(grid(ps, cols));
            showPage(y);
        }

        // ---------- PRODUCT
        void openProduct(Product p) { product(p); }

        void product(Product p) {
            if (!page.equals("product") && renderer != null) backTo = renderer;
            page = "product"; renderer = () -> product(p);
            boolean c = compact(); int iw = innerW();
            final int[] ci = {0}, qty = {1};
            final String[] size = {p.sizes.get(0)};
            JPanel y = vbox();
            RButton back = new RButton(ARROW.equals("\u2192") ? "\u2190  Back" : "< Back", RButton.Kind.GHOST).small();
            back.setBorder(new EmptyBorder(9, 4, 9, 18)); back.setAlignmentX(0f); back.addActionListener(e -> { if (backTo != null) backTo.run(); else home(); });
            y.add(back);
            y.add(gap(8));

            int colW = c ? iw : (iw - 40) / 2;
            JComponent artBox = new JComponent() {
                protected void paintComponent(Graphics g0) {
                    Graphics2D g = g2(g0);
                    RoundRectangle2D rr = new RoundRectangle2D.Double(0, 0, getWidth() - 1, getHeight() - 1, 30, 30);
                    g.setColor(ART_BG); g.fill(rr);
                    g.clip(rr);
                    art(g, p, p.color(ci[0]), 0, 0, getWidth(), getHeight());
                    String b = p.sale() ? "-" + p.pct() + "% OFF" : p.badge;
                    if (!b.isEmpty()) {
                        g.setFont(font(Font.BOLD, 12));
                        int bw = g.getFontMetrics().stringWidth(b) + 22;
                        g.setColor(p.sale() ? ACCENT : NAVY); g.fillRoundRect(18, 18, bw, 26, 26, 26);
                        g.setColor(WHITE); g.drawString(b, 29, 36);
                    }
                    g.dispose();
                }
            };
            int artH = (int) (colW * (c ? 0.80 : 0.92));
            artBox.setPreferredSize(new Dimension(colW, artH));

            JPanel d = vbox();
            d.add(label(p.category.toUpperCase(), Font.BOLD, 12, BLUE));
            d.add(gap(6));
            d.add(html(p.name, Math.max(200, colW - 10), c ? 24 : 32, TEXT));
            ((JLabel) d.getComponent(d.getComponentCount() - 1)).setFont(font(Font.BOLD, c ? 24 : 32));
            d.add(gap(8));
            JComponent rate = new JComponent() {
                public Dimension getPreferredSize() { return new Dimension(300, 22); }
                public Dimension getMaximumSize() { return new Dimension(300, 22); }
                protected void paintComponent(Graphics g0) {
                    Graphics2D g = g2(g0);
                    for (int i = 0; i < 5; i++) icon(g, "star", i * 19, 1, 18, i < Math.round(p.rating) ? STAR : LINE, true);
                    g.setFont(font(Font.BOLD, 13)); g.setColor(TEXT);
                    g.drawString(String.format(Locale.US, "%.1f", p.rating), 100, 16);
                    g.setFont(font(Font.PLAIN, 13)); g.setColor(MUTED);
                    g.drawString("(" + p.reviews + " reviews)", 128, 16);
                    g.dispose();
                }
            };
            rate.setAlignmentX(0f);
            d.add(rate);
            d.add(gap(12));
            JComponent price = new JComponent() {
                public Dimension getPreferredSize() { return new Dimension(300, 38); }
                public Dimension getMaximumSize() { return new Dimension(300, 38); }
                protected void paintComponent(Graphics g0) {
                    Graphics2D g = g2(g0);
                    g.setFont(font(Font.BOLD, 30)); g.setColor(ACCENT);
                    g.drawString(money(p.price), 0, 30);
                    if (p.sale()) {
                        int x = g.getFontMetrics().stringWidth(money(p.price)) + 12;
                        g.setFont(font(Font.PLAIN, 16)); g.setColor(MUTED);
                        g.drawString(money(p.oldPrice), x, 30);
                        g.drawLine(x, 24, x + g.getFontMetrics().stringWidth(money(p.oldPrice)), 24);
                    }
                    g.dispose();
                }
            };
            price.setAlignmentX(0f);
            d.add(price);
            d.add(gap(8));
            d.add(html(p.desc, Math.max(200, colW - 10), 14, new Color(0x4A5565)));
            d.add(gap(18));

            JLabel colorLabel = label("Color:  " + p.colorNames.get(0), Font.BOLD, 13, TEXT);
            d.add(colorLabel);
            d.add(gap(8));
            JPanel sw = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0)); sw.setOpaque(false); sw.setAlignmentX(0f);
            for (int i = 0; i < p.colors.size(); i++) {
                final int idx = i;
                sw.add(new Swatch(p.colors.get(i), () -> ci[0] == idx, () -> {
                    ci[0] = idx; colorLabel.setText("Color:  " + p.colorNames.get(idx)); artBox.repaint(); sw.repaint();
                }));
            }
            d.add(fixH(sw));
            d.add(gap(14));

            d.add(label("Size", Font.BOLD, 13, TEXT));
            d.add(gap(8));
            List<JComponent> sizeChips = new ArrayList<>();
            for (String s : p.sizes) sizeChips.add(new Chip(s, () -> size[0].equals(s), () -> size[0] = s, 14));
            d.add(wrapRow(sizeChips, colW, 8, 8));
            d.add(gap(8));

            d.add(label("Quantity", Font.BOLD, 13, TEXT));
            d.add(gap(8));
            d.add(new Stepper(1, 1, 10, v -> qty[0] = v));
            d.add(gap(22));

            RButton add = new RButton("Add to Cart", RButton.Kind.OUTLINE), buy = new RButton("Buy Now", RButton.Kind.PRIMARY);
            add.addActionListener(e -> addToCart(p, size[0], p.colorNames.get(ci[0]), qty[0]));
            buy.addActionListener(e -> { addToCartQuiet(p, size[0], p.colorNames.get(ci[0]), qty[0]); checkout(); });
            JPanel btns = new JPanel(new GridLayout(1, 2, 10, 0)); btns.setOpaque(false); btns.add(add); btns.add(buy);
            JPanel brow = new JPanel(new BorderLayout(10, 0)); brow.setOpaque(false); brow.setAlignmentX(0f);
            brow.add(btns, BorderLayout.CENTER);
            Card heart = new Card(new BorderLayout(), 24);
            heart.add(new IconBtn("heart", 22, 48, () -> toggleFav(p)).fill(() -> isFav(p)));
            brow.add(heart, BorderLayout.EAST);
            d.add(fixH(brow));
            d.add(gap(14));
            d.add(label("Free shipping over $100  |  30-day returns", Font.PLAIN, 12, MUTED));

            if (c) {
                y.add(left(artBox)); y.add(gap(16)); y.add(d);
            } else {
                JPanel two = new JPanel(new GridLayout(1, 2, 40, 0)); two.setOpaque(false); two.setAlignmentX(0f);
                JPanel l = new JPanel(new BorderLayout()); l.setOpaque(false); l.add(artBox, BorderLayout.NORTH);
                two.add(l); two.add(d);
                y.add(two);
            }
            y.add(gap(c ? 28 : 44));
            y.add(head("You may also like", null, null));
            y.add(gap(12));
            List<Product> rel = new ArrayList<>();
            for (Product o : store.products) if (o != p && o.category.equals(p.category)) rel.add(o);
            for (Product o : store.products) if (o != p && !rel.contains(o) && rel.size() < 8) rel.add(o);
            int cols = gridCols();
            y.add(grid(new ArrayList<>(rel.subList(0, Math.min(rel.size(), c ? 4 : cols))), cols));
            showPage(y);
        }

        // ---------- FAVORITES
        void favorites() {
            page = "fav"; renderer = this::favorites;
            boolean c = compact();
            JPanel y = vbox();
            y.add(label("Favorites", Font.BOLD, c ? 24 : 30, TEXT));
            y.add(gap(14));
            List<Product> ps = new ArrayList<>();
            for (int id : store.favs(key())) { Product p = store.product(id); if (p != null) ps.add(p); }
            if (ps.isEmpty())
                y.add(emptyState("No favorites yet", "Tap the heart on any product to save it here.", "Browse products",
                        () -> { shopCat = "All"; shopQuery = ""; shop(); }));
            else y.add(grid(ps, gridCols()));
            showPage(y);
        }

        // ---------- CART
        void addToCartQuiet(Product p, String size, String color, int qty) { store.addToCart(key(), p, size, color, qty); }

        void addToCart(Product p, String size, String color, int qty) {
            addToCartQuiet(p, size, color, qty);
            toast("Added to cart  |  " + p.name + " (" + size + ")");
            repaint();
        }

        double[] totals() {
            double sub = 0;
            for (CartItem c : cart()) sub += c.p.price * c.qty;
            double ship = (sub >= 100 || sub == 0) ? 0 : 7.99, disc = promo.equals("BLUE10") ? sub * 0.10 : 0;
            return new double[]{sub, ship, disc, sub + ship - disc};
        }

        Color colorOf(Product p, String name) {
            int i = p.colorNames.indexOf(name);
            return p.color(i < 0 ? 0 : i);
        }

        JComponent cartRow(CartItem it) {
            boolean c = compact(); int isz = c ? 80 : 100;
            Card row = new Card(new BorderLayout(14, 0), 20);
            row.setBorder(new EmptyBorder(12, 12, 12, 14)); row.setAlignmentX(0f);
            JComponent a = new JComponent() {
                protected void paintComponent(Graphics g0) {
                    Graphics2D g = g2(g0);
                    RoundRectangle2D rr = new RoundRectangle2D.Double(0, 0, getWidth(), getHeight(), 16, 16);
                    g.setColor(ART_BG); g.fill(rr); g.clip(rr);
                    art(g, it.p, colorOf(it.p, it.color), 0, 0, getWidth(), getHeight());
                    g.dispose();
                }
            };
            a.setPreferredSize(new Dimension(isz, isz)); a.setCursor(HAND);
            a.addMouseListener(new MouseAdapter() { public void mouseClicked(MouseEvent e) { product(it.p); } });
            JPanel mid = vbox();
            mid.add(Box.createVerticalGlue());
            JLabel n = label(it.p.name, Font.BOLD, c ? 14 : 16, TEXT); mid.add(n);
            mid.add(gap(3));
            mid.add(label("Size " + it.size + "  |  " + it.color, Font.PLAIN, 12, MUTED));
            mid.add(gap(8));
            mid.add(label(money(it.p.price * it.qty), Font.BOLD, c ? 15 : 17, NAVY));
            mid.add(Box.createVerticalGlue());
            JPanel east = new JPanel(); east.setLayout(new BoxLayout(east, BoxLayout.Y_AXIS)); east.setOpaque(false);
            IconBtn del = new IconBtn("trash", 18, 32, () -> {
                cart().remove(it); store.saveCarts(); cartPage();
            }).color(MUTED);
            del.setAlignmentX(1f);
            Stepper st = new Stepper(it.qty, 1, 10, v -> { it.qty = v; store.saveCarts(); cartPage(); });
            st.setAlignmentX(1f);
            east.add(del); east.add(Box.createVerticalGlue()); east.add(st);
            row.add(a, BorderLayout.WEST); row.add(mid, BorderLayout.CENTER); row.add(east, BorderLayout.EAST);
            return fixH(row);
        }

        JComponent summary(boolean checkout) {
            double[] t = totals();
            Card s = new Card(new BorderLayout(), 22);
            s.setBorder(new EmptyBorder(20, 20, 20, 20)); s.setAlignmentX(0f);
            JPanel in = vbox();
            in.add(label("Order summary", Font.BOLD, 18, TEXT));
            in.add(gap(14));
            in.add(line("Subtotal", money(t[0]), false, TEXT));
            in.add(gap(8));
            in.add(line("Shipping", t[1] == 0 ? "Free" : money(t[1]), false, t[1] == 0 ? OK : TEXT));
            if (t[2] > 0) { in.add(gap(8)); in.add(line("Promo BLUE10", "-" + money(t[2]), false, OK)); }
            in.add(gap(12));
            JSeparator sep = new JSeparator(); sep.setForeground(LINE); sep.setAlignmentX(0f);
            in.add(fixH(sep));
            in.add(gap(12));
            in.add(line("Total", money(t[3]), true, NAVY));
            if (t[0] > 0 && t[0] < 100) { in.add(gap(8)); in.add(label("Add " + money(100 - t[0]) + " more for free shipping", Font.PLAIN, 12, ACCENT)); }
            if (!checkout) {
                in.add(gap(16));
                JPanel pr = new JPanel(new BorderLayout(8, 0)); pr.setOpaque(false); pr.setAlignmentX(0f);
                RField code = new RField("Promo code (try BLUE10)", null);
                code.setText(promo);
                RButton ap = new RButton("Apply", RButton.Kind.LIGHT).small();
                ap.addActionListener(e -> {
                    String v = code.getText().trim().toUpperCase();
                    if (v.isEmpty()) { promo = ""; cartPage(); return; }
                    if (v.equals("BLUE10")) { promo = v; toast("Promo applied: 10% off"); cartPage(); }
                    else toast("Invalid promo code");
                });
                pr.add(code, BorderLayout.CENTER); pr.add(ap, BorderLayout.EAST);
                in.add(fixH(pr));
                in.add(gap(16));
                RButton co = stretch(new RButton("Checkout", RButton.Kind.PRIMARY));
                co.addActionListener(e -> checkout());
                in.add(co);
                in.add(gap(8));
                RButton more = stretch(new RButton("Continue shopping", RButton.Kind.GHOST));
                more.addActionListener(e -> { shopCat = "All"; shopQuery = ""; shop(); });
                in.add(more);
            }
            s.add(in);
            return s;
        }

        JComponent line(String a, String b, boolean big, Color vc) {
            JPanel p = new JPanel(new BorderLayout()); p.setOpaque(false); p.setAlignmentX(0f);
            p.add(label(a, big ? Font.BOLD : Font.PLAIN, big ? 17 : 14, big ? TEXT : MUTED), BorderLayout.WEST);
            JLabel v = label(b, Font.BOLD, big ? 20 : 14, vc);
            p.add(v, BorderLayout.EAST);
            return fixH(p);
        }

        void cartPage() {
            page = "cart"; renderer = this::cartPage;
            boolean c = compact(); int iw = innerW();
            JPanel y = vbox();
            List<CartItem> items = cart();
            y.add(label("Shopping cart" + (items.isEmpty() ? "" : " (" + cartCount() + ")"), Font.BOLD, c ? 24 : 30, TEXT));
            y.add(gap(14));
            if (items.isEmpty()) {
                y.add(emptyState("Your cart is empty", "Looks like you haven't added anything yet.", "Start shopping",
                        () -> { shopCat = "All"; shopQuery = ""; shop(); }));
            } else {
                JPanel list = vbox();
                for (CartItem it : items) { list.add(cartRow(it)); list.add(gap(10)); }
                if (c) { y.add(list); y.add(gap(6)); y.add(summary(false)); }
                else {
                    JPanel two = new JPanel(new BorderLayout(24, 0)); two.setOpaque(false); two.setAlignmentX(0f);
                    two.add(list, BorderLayout.CENTER);
                    JComponent sm = summary(false);
                    JPanel r = new JPanel(new BorderLayout()); r.setOpaque(false);
                    r.setPreferredSize(new Dimension(Math.min(380, iw / 3 + 40), sm.getPreferredSize().height));
                    r.add(sm, BorderLayout.NORTH);
                    two.add(r, BorderLayout.EAST);
                    y.add(two);
                }
            }
            showPage(y);
            main.repaint();
        }

        // ---------- CHECKOUT
        void checkout() {
            if (cart().isEmpty()) { cartPage(); return; }
            if (user == null) { showAuth("Please log in to place your order.", this::checkout); return; }
            page = "cart"; renderer = this::checkout;
            boolean c = compact(); int iw = innerW();
            JPanel y = vbox();
            y.add(label("Checkout", Font.BOLD, c ? 24 : 30, TEXT));
            y.add(gap(14));

            Card form = new Card(new BorderLayout(), 22);
            form.setBorder(new EmptyBorder(22, 22, 22, 22)); form.setAlignmentX(0f);
            JPanel f = vbox();
            f.add(label("Delivery details", Font.BOLD, 18, TEXT));
            f.add(gap(14));
            RField name = new RField("Full name", null), phone = new RField("Phone number", null),
                    city = new RField("City", null), addr = new RField("Street, building, apartment", null);
            name.setText(user.name); phone.setText(user.phone); addr.setText(user.address);
            for (Object[] o : new Object[][]{{"Full name", name}, {"Phone", phone}, {"City", city}, {"Address", addr}}) {
                f.add(label((String) o[0], Font.BOLD, 12, TEXT)); f.add(gap(6));
                JComponent fld = (JComponent) o[1]; fld.setAlignmentX(0f); f.add(fixH(fld)); f.add(gap(12));
            }
            f.add(label("Payment", Font.BOLD, 12, TEXT));
            f.add(gap(8));
            final String[] pay = {"Cash on delivery"};
            List<JComponent> pc = new ArrayList<>();
            for (String s : new String[]{"Cash on delivery", "Card on delivery", "Bank transfer"})
                pc.add(new Chip(s, () -> pay[0].equals(s), () -> pay[0] = s, 13));
            f.add(wrapRow(pc, c ? iw - 44 : iw / 2 - 60, 8, 8));
            f.add(gap(6));
            JLabel err = label(" ", Font.BOLD, 13, DANGER);
            f.add(err);
            f.add(gap(8));
            RButton place = stretch(new RButton("Place order", RButton.Kind.PRIMARY));
            place.addActionListener(e -> {
                if (name.getText().trim().isEmpty() || phone.getText().trim().length() < 6 || city.getText().trim().isEmpty() || addr.getText().trim().isEmpty()) {
                    err.setText("Please fill in all delivery details."); return;
                }
                user.name = name.getText().trim(); user.phone = phone.getText().trim(); user.address = addr.getText().trim() + ", " + city.getText().trim();
                store.saveUsers();
                double total = totals()[3];
                Order o = store.placeOrder(user, new ArrayList<>(cart()), total, user.name, user.phone, user.address, pay[0]);
                cart().clear(); store.saveCarts(); promo = "";
                done(o);
            });
            f.add(place);
            form.add(f);

            if (c) { y.add(form); y.add(gap(14)); y.add(summary(true)); }
            else {
                JPanel two = new JPanel(new BorderLayout(24, 0)); two.setOpaque(false); two.setAlignmentX(0f);
                two.add(form, BorderLayout.CENTER);
                JComponent sm = summary(true);
                JPanel r = new JPanel(new BorderLayout()); r.setOpaque(false);
                r.setPreferredSize(new Dimension(Math.min(380, iw / 3 + 40), sm.getPreferredSize().height));
                r.add(sm, BorderLayout.NORTH);
                two.add(r, BorderLayout.EAST);
                y.add(two);
            }
            showPage(y);
        }

        void done(Order o) {
            page = "profile"; renderer = () -> done(o);
            JPanel y = vbox();
            Card c = new Card(new BorderLayout(), 26);
            JPanel in = vbox(); in.setBorder(new EmptyBorder(40, 24, 40, 24));
            JComponent ok = new JComponent() {
                protected void paintComponent(Graphics g0) {
                    Graphics2D g = g2(g0);
                    g.setColor(alpha(OK, 30)); g.fillOval(getWidth() / 2 - 44, 0, 88, 88);
                    g.setColor(OK); g.fillOval(getWidth() / 2 - 30, 14, 60, 60);
                    icon(g, "check", getWidth() / 2.0 - 15, 29, 30, WHITE, false);
                    g.dispose();
                }
            };
            ok.setPreferredSize(new Dimension(100, 92)); ok.setMaximumSize(new Dimension(Integer.MAX_VALUE, 92)); ok.setAlignmentX(0.5f);
            JLabel a = label("Thank you for your order!", Font.BOLD, 24, NAVY); a.setAlignmentX(0.5f);
            JLabel b = label("Order " + o.id + "  |  Total " + money(o.total), Font.BOLD, 15, TEXT); b.setAlignmentX(0.5f);
            JLabel d = label("We'll contact you on " + o.phone + " to confirm delivery.", Font.PLAIN, 14, MUTED); d.setAlignmentX(0.5f);
            RButton v = new RButton("View my orders", RButton.Kind.PRIMARY), s = new RButton("Continue shopping", RButton.Kind.OUTLINE);
            v.addActionListener(e -> profile()); s.addActionListener(e -> home());
            JPanel row = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 0)); row.setOpaque(false); row.add(v); row.add(s);
            row.setAlignmentX(0.5f);
            in.add(ok); in.add(gap(14)); in.add(a); in.add(gap(8)); in.add(b); in.add(gap(6)); in.add(d); in.add(gap(24)); in.add(row);
            c.add(in); c.setAlignmentX(0f);
            y.add(c);
            showPage(y);
        }

        // ---------- PROFILE
        void profile() {
            page = "profile"; renderer = this::profile;
            boolean c = compact();
            JPanel y = vbox();
            if (user == null) {
                y.add(label("Profile", Font.BOLD, c ? 24 : 30, TEXT));
                y.add(gap(14));
                Card cd = new Card(new BorderLayout(), 22); cd.setAlignmentX(0f);
                JPanel in = vbox(); in.setBorder(new EmptyBorder(30, 24, 30, 24));
                JLabel t = label("Welcome to BlueStar", Font.BOLD, 20, NAVY), s = label("Log in to see your orders and sync your cart and favorites.", Font.PLAIN, 14, MUTED);
                RButton li = new RButton("Log in / Sign up", RButton.Kind.PRIMARY);
                li.addActionListener(e -> showAuth("", null));
                in.add(t); in.add(gap(6)); in.add(s); in.add(gap(18)); in.add(li);
                cd.add(in); y.add(cd);
                showPage(y);
                return;
            }
            Card top = new Card(new BorderLayout(16, 0), 22);
            top.setBorder(new EmptyBorder(18, 18, 18, 18)); top.setAlignmentX(0f);
            JComponent av = new JComponent() {
                protected void paintComponent(Graphics g0) {
                    Graphics2D g = g2(g0);
                    g.setColor(NAVY); g.fillOval(0, 0, getWidth() - 1, getHeight() - 1);
                    g.setColor(WHITE); g.setFont(font(Font.BOLD, 26));
                    String ch = user.name.isEmpty() ? "?" : user.name.substring(0, 1).toUpperCase();
                    g.drawString(ch, (getWidth() - g.getFontMetrics().stringWidth(ch)) / 2, (getHeight() + g.getFontMetrics().getAscent() - g.getFontMetrics().getDescent()) / 2);
                    g.dispose();
                }
            };
            av.setPreferredSize(new Dimension(64, 64));
            JPanel who = vbox();
            who.add(Box.createVerticalGlue());
            who.add(label(user.name, Font.BOLD, 20, TEXT)); who.add(gap(2)); who.add(label(user.email, Font.PLAIN, 13, MUTED));
            who.add(Box.createVerticalGlue());
            RButton lo = new RButton("Log out", RButton.Kind.DANGER).small();
            lo.addActionListener(e -> logout());
            JPanel lw = new JPanel(new GridBagLayout()); lw.setOpaque(false); lw.add(lo);
            top.add(av, BorderLayout.WEST); top.add(who, BorderLayout.CENTER); top.add(lw, BorderLayout.EAST);
            y.add(fixH(top));
            y.add(gap(16));

            Card det = new Card(new BorderLayout(), 22);
            det.setBorder(new EmptyBorder(20, 20, 20, 20)); det.setAlignmentX(0f);
            JPanel f = vbox();
            f.add(label("Account details", Font.BOLD, 18, TEXT)); f.add(gap(14));
            RField n = new RField("Full name", null), ph = new RField("Phone", null), ad = new RField("Delivery address", null);
            n.setText(user.name); ph.setText(user.phone); ad.setText(user.address);
            for (Object[] o : new Object[][]{{"Full name", n}, {"Phone", ph}, {"Address", ad}}) {
                f.add(label((String) o[0], Font.BOLD, 12, TEXT)); f.add(gap(6));
                JComponent fld = (JComponent) o[1]; fld.setAlignmentX(0f); f.add(fixH(fld)); f.add(gap(12));
            }
            RButton sv = new RButton("Save changes", RButton.Kind.PRIMARY).small();
            sv.setAlignmentX(0f);
            sv.addActionListener(e -> {
                if (n.getText().trim().length() < 2) { toast("Please enter your name"); return; }
                user.name = n.getText().trim(); user.phone = ph.getText().trim(); user.address = ad.getText().trim();
                store.saveUsers(); toast("Profile saved"); profile();
            });
            f.add(sv);
            det.add(f);
            y.add(det);
            y.add(gap(24));

            y.add(label("My orders", Font.BOLD, 20, TEXT));
            y.add(gap(12));
            List<Order> os = store.ordersOf(user.email);
            if (os.isEmpty()) {
                y.add(label("You haven't placed any orders yet.", Font.PLAIN, 14, MUTED));
            }
            for (Order o : os) {
                Card oc = new Card(new BorderLayout(), 20);
                oc.setBorder(new EmptyBorder(14, 16, 14, 16)); oc.setAlignmentX(0f);
                JPanel l = vbox();
                l.add(label(o.id, Font.BOLD, 15, TEXT)); l.add(gap(2));
                l.add(label(o.date + "  |  " + o.payment, Font.PLAIN, 12, MUTED)); l.add(gap(6));
                StringBuilder names = new StringBuilder(); int cnt = 0;
                for (String it : o.items.split(";")) {
                    String[] q = it.split("~");
                    Product p = store.product((int) num(col(q, 0), -1));
                    int qn = (int) num(col(q, 3), 1); cnt += qn;
                    if (p != null) { if (names.length() > 0) names.append(", "); names.append(p.name).append(" x").append(qn); }
                }
                JLabel il = html(names.toString(), c ? innerW() - 190 : innerW() - 330, 13, new Color(0x4A5565));
                l.add(il);
                JPanel r = vbox();
                JLabel tot = label(money(o.total), Font.BOLD, 17, NAVY); tot.setAlignmentX(1f);
                JLabel stt = label(o.status, Font.BOLD, 12, ACCENT); stt.setAlignmentX(1f);
                JLabel cn = label(cnt + (cnt == 1 ? " item" : " items"), Font.PLAIN, 12, MUTED); cn.setAlignmentX(1f);
                r.add(tot); r.add(gap(2)); r.add(cn); r.add(gap(2)); r.add(stt);
                oc.add(l, BorderLayout.CENTER); oc.add(r, BorderLayout.EAST);
                y.add(fixH(oc)); y.add(gap(10));
            }
            showPage(y);
        }
    }

    // =====================================================================
    //  MAIN
    // =====================================================================
    public static void main(String[] args) {
        System.setProperty("awt.useSystemAAFontSettings", "on");
        System.setProperty("swing.aatext", "true");
        boolean phone = args.length > 0 && args[0].equalsIgnoreCase("phone");
        SwingUtilities.invokeLater(() -> {
            try { UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName()); } catch (Exception e) { /* ignore */ }
            JFrame f = new JFrame("BlueStar");
            f.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            BufferedImage ic = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = ic.createGraphics();
            paintMark(g, 2, 2, 60, LOGO);
            g.dispose();
            f.setIconImage(ic);
            Shell s = new Shell(f);
            f.setContentPane(s);
            f.setMinimumSize(new Dimension(340, 560));
            f.setSize(phone ? new Dimension(410, 840) : new Dimension(1200, 800));
            f.setLocationRelativeTo(null);
            f.setVisible(true);
        });
    }
}
