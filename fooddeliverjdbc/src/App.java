import com.sun.net.httpserver.*;
import java.io.*;
import java.net.InetSocketAddress;
import java.sql.*;
import java.util.Scanner;

public class App {

    private static final String DB_NAME = "testingdb";
    private static final String URL = "jdbc:mysql://localhost:3306/";
    private static final String USER = "root";
    private static final String PASS = "Ukulsum@2402";

    public static void main(String[] args) throws Exception {
        setupDatabase();

        // Start Web Server in a background thread
        Thread serverThread = new Thread(() -> {
            try {
                HttpServer server = HttpServer.create(new InetSocketAddress(8080), 0);
                server.createContext("/", new UIHandler());
                server.createContext("/api/restaurants", new ApiHandler());
                server.setExecutor(null);
                server.start();
            } catch (IOException e) {
                e.printStackTrace();
            }
        });
        serverThread.setDaemon(true);
        serverThread.start();

        System.out.println("🚀 Web Server started at http://localhost:8080");

        // CLI Switch-Case Menu
        Scanner sc = new Scanner(System.in);
        while (true) {
            System.out.println("\n--- 🍔 FoodieExpress Admin Panel ---");
            System.out.println("1. View All Restaurants (Table Format)");
            System.out.println("2. Insert New Restaurant");
            System.out.println("3. Delete Restaurant by ID");
            System.out.println("4. Exit");
            System.out.print("Select an option: ");

            int choice = sc.nextInt();
            sc.nextLine(); // Consume newline

            switch (choice) {
                case 1:
                    displayTable();
                    break;
                case 2:
                    insertRestaurant(sc);
                    break;
                case 3:
                    deleteRestaurant(sc);
                    break;
                case 4:
                    System.out.println("Shutting down Admin Panel...");
                    System.exit(0);
                default:
                    System.out.println("⚠️ Invalid option. Try again.");
            }
        }
    }

    private static void setupDatabase() throws Exception {
        Class.forName("com.mysql.cj.jdbc.Driver");
        try (Connection con = DriverManager.getConnection(URL, USER, PASS)) {
            Statement stmt = con.createStatement();
            stmt.executeUpdate("CREATE DATABASE IF NOT EXISTS " + DB_NAME);
            stmt.execute("USE " + DB_NAME);
            stmt.executeUpdate("CREATE TABLE IF NOT EXISTS restaurants (" +
                    "id INT PRIMARY KEY AUTO_INCREMENT, name VARCHAR(100), cuisine VARCHAR(100), " +
                    "rating DECIMAL(2,1), time VARCHAR(20), price INT, cover VARCHAR(500))");
        }
    }

    private static void displayTable() {
        try (Connection con = DriverManager.getConnection(URL + DB_NAME, USER, PASS)) {
            Statement stmt = con.createStatement();
            ResultSet rs = stmt.executeQuery("SELECT * FROM restaurants");
            System.out.println("\nID | Name                 | Cuisine         | Rating | Price");
            System.out.println("------------------------------------------------------------");
            while (rs.next()) {
                System.out.printf("%-2d | %-20s | %-15s | %-6.1f | ₹%d\n",
                        rs.getInt("id"), rs.getString("name"), rs.getString("cuisine"),
                        rs.getDouble("rating"), rs.getInt("price"));
            }
        } catch (Exception e) { System.out.println("Error: " + e.getMessage()); }
    }

    private static void insertRestaurant(Scanner sc) {
        try (Connection con = DriverManager.getConnection(URL + DB_NAME, USER, PASS)) {
            System.out.print("Name: "); String name = sc.nextLine();
            System.out.print("Cuisine: "); String cuisine = sc.nextLine();
            System.out.print("Rating (1-5): "); double rating = sc.nextDouble();
            sc.nextLine(); // consume newline
            System.out.print("Delivery Time (e.g. 20 min): "); String time = sc.nextLine();
            System.out.print("Price for Two: "); int price = sc.nextInt();
            sc.nextLine(); // consume newline
            System.out.print("Image URL: "); String cover = sc.nextLine();

            String sql = "INSERT INTO restaurants (name, cuisine, rating, time, price, cover) VALUES (?, ?, ?, ?, ?, ?)";
            PreparedStatement pstmt = con.prepareStatement(sql);
            pstmt.setString(1, name);
            pstmt.setString(2, cuisine);
            pstmt.setDouble(3, rating);
            pstmt.setString(4, time);
            pstmt.setInt(5, price);
            pstmt.setString(6, cover);
            pstmt.executeUpdate();
            System.out.println("✅ Restaurant added! Refresh your browser to see it.");
        } catch (Exception e) { System.out.println("Error: " + e.getMessage()); }
    }

    private static void deleteRestaurant(Scanner sc) {
        System.out.print("Enter ID to delete: ");
        int id = sc.nextInt();
        try (Connection con = DriverManager.getConnection(URL + DB_NAME, USER, PASS)) {
            PreparedStatement pstmt = con.prepareStatement("DELETE FROM restaurants WHERE id = ?");
            pstmt.setInt(1, id);
            int rows = pstmt.executeUpdate();
            if (rows > 0) System.out.println("✅ Successfully deleted ID: " + id);
            else System.out.println("❌ ID not found.");
        } catch (Exception e) { System.out.println("Error: " + e.getMessage()); }
    }

    // WEB HANDLERS
    static class UIHandler implements HttpHandler {
        public void handle(HttpExchange t) throws IOException {
            // NOTE: Paste your original detailed HTML here. 
            // I'm using a placeholder for the fetch logic to connect to the DB.
            String htmlContent = "<!DOCTYPE html><html><head><script src='https://cdn.tailwindcss.com'></script></head>" +
                "<body class='bg-gray-100'><nav class='p-4 bg-orange-600 text-white font-bold text-xl'>FoodieExpress Dashboard</nav>" +
                "<div id='restaurantGrid' class='grid grid-cols-1 md:grid-cols-3 gap-6 p-8'></div>" +
                "<script>async function load() {" +
                " const r = await fetch('/api/restaurants'); const data = await r.json();" +
                " document.getElementById('restaurantGrid').innerHTML = data.map(i => `" +
                " <div class='bg-white p-4 rounded-xl shadow-md'>" +
                "  <img src='${i.cover}' class='w-full h-40 object-cover rounded-lg'>" +
                "  <h2 class='text-xl font-bold mt-2'>${i.name}</h2>" +
                "  <p class='text-gray-600'>${i.cuisine} • ${i.time}</p>" +
                "  <div class='mt-2 flex justify-between'><span class='text-orange-600 font-bold'>${i.rating}★</span><span>₹${i.price} for 2</span></div>" +
                " </div>`).join('');" +
                "} load();</script></body></html>";

            t.sendResponseHeaders(200, htmlContent.length());
            OutputStream os = t.getResponseBody();
            os.write(htmlContent.getBytes());
            os.close();
        }
    }

    static class ApiHandler implements HttpHandler {
        public void handle(HttpExchange t) throws IOException {
            StringBuilder json = new StringBuilder("[");
            try (Connection con = DriverManager.getConnection(URL + DB_NAME, USER, PASS)) {
                ResultSet rs = con.createStatement().executeQuery("SELECT * FROM restaurants");
                while (rs.next()) {
                    json.append(String.format("{\"id\":%d,\"name\":\"%s\",\"cuisine\":\"%s\",\"rating\":%.1f,\"time\":\"%s\",\"price\":%d,\"cover\":\"%s\"},",
                            rs.getInt("id"), rs.getString("name"), rs.getString("cuisine"), rs.getDouble("rating"), rs.getString("time"), rs.getInt("price"), rs.getString("cover")));
                }
                if (json.length() > 1) json.setLength(json.length() - 1);
            } catch (Exception e) {}
            json.append("]");
            t.getResponseHeaders().set("Content-Type", "application/json");
            t.sendResponseHeaders(200, json.toString().length());
            t.getResponseBody().write(json.toString().getBytes());
            t.getResponseBody().close();
        }
    }
}