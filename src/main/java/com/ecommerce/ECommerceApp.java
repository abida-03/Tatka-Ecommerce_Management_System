package com.ecommerce;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.image.Image;
import javafx.stage.Stage;
import com.ecommerce.util.DatabaseUtil;
import com.ecommerce.model.User;
import com.ecommerce.dao.ProductDAO;
import com.ecommerce.model.Product;

import java.io.IOException;
import java.sql.Connection;
import java.sql.Statement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class ECommerceApp extends Application {

	private static Stage primaryStage;
	private static User currentUser;

	@Override
	public void start(Stage stage) throws IOException {
		primaryStage = stage;
		
		// Initialize SQLite database
		System.out.println("Initializing SQLite database...");
		DatabaseUtil.initializeDatabase();
		
		// Initialize database tables and sample data
		initializeDatabaseTables();
		
		// Test database connection
		if (!testDatabaseConnection()) {
			showDatabaseError();
			return;
		}
		
		// Normalize product image URLs on startup
		try {
			normalizeProductImageUrls();
		} catch (Exception ignore) {}
		
		// Load the login screen
		FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/Login.fxml"));
		Parent root = loader.load();
		
		Scene scene = new Scene(root, 1200, 800);
		scene.getStylesheets().add(getClass().getResource("/css/styles.css").toExternalForm());
		
		stage.setTitle("E-Commerce Store");
		stage.setScene(scene);
		stage.setMinWidth(1000);
		stage.setMinHeight(700);
		
		// Set application icon
		try {
			stage.getIcons().add(new Image(getClass().getResourceAsStream("/images/icon.png")));
		} catch (Exception e) {
			// Icon not found, continue without it
		}
		
		stage.show();
	}

	private void migrateOrdersTable(Connection conn) {
		try (Statement stmt = conn.createStatement()) {
			stmt.executeUpdate("ALTER TABLE orders ADD COLUMN shipping_country TEXT");
			System.out.println("Added column: shipping_country");
		} catch (Exception e) {
			System.out.println("shipping_country already exists or error: " + e.getMessage());
		}
		try (Statement stmt = conn.createStatement()) {
			stmt.executeUpdate("ALTER TABLE orders ADD COLUMN payment_method TEXT");
			System.out.println("Added column: payment_method");
		} catch (Exception e) {
			System.out.println("payment_method already exists or error: " + e.getMessage());
		}
		try (Statement stmt = conn.createStatement()) {
			stmt.executeUpdate("ALTER TABLE orders ADD COLUMN payment_status TEXT");
			System.out.println("Added column: payment_status");
		} catch (Exception e) {
			System.out.println("payment_status already exists or error: " + e.getMessage());
		}
	}

	private void migrateProductsTable(Connection conn) {
		try (Statement stmt = conn.createStatement()) {
			stmt.executeUpdate("ALTER TABLE products ADD COLUMN pricing_unit TEXT DEFAULT 'PER_UNIT' CHECK (pricing_unit IN ('PER_UNIT','PER_KG'))");
			System.out.println("Added column: products.pricing_unit");
		} catch (Exception e) {
			System.out.println("pricing_unit already exists or error: " + e.getMessage());
		}
		try (Statement stmt = conn.createStatement()) {
			stmt.executeUpdate("UPDATE products SET pricing_unit = 'PER_UNIT' WHERE pricing_unit IS NULL OR pricing_unit = ''");
			System.out.println("Backfilled pricing_unit to PER_UNIT where null/empty");
		} catch (Exception e) {
			System.out.println("pricing_unit backfill skipped: " + e.getMessage());
		}
	}

	private void initializeDatabaseTables() {
		try (Connection conn = DatabaseUtil.getConnection()) {
			System.out.println("Creating database tables...");
			
			// Create users table
			String createUsers = 
				"CREATE TABLE IF NOT EXISTS users (" +
				"id INTEGER PRIMARY KEY AUTOINCREMENT," +
				"email TEXT UNIQUE NOT NULL," +
				"password TEXT NOT NULL," +
				"first_name TEXT NOT NULL," +
				"last_name TEXT NOT NULL," +
				"phone TEXT," +
				"address TEXT," +
				"city TEXT," +
				"state TEXT," +
				"zip_code TEXT," +
				"country TEXT DEFAULT 'USA'," +
				"role TEXT DEFAULT 'CUSTOMER' CHECK (role IN ('ADMIN', 'CUSTOMER'))," +
				"created_at DATETIME DEFAULT CURRENT_TIMESTAMP," +
				"updated_at DATETIME DEFAULT CURRENT_TIMESTAMP" +
				")";
			
			// Create categories table
			String createCategories = 
				"CREATE TABLE IF NOT EXISTS categories (" +
				"id INTEGER PRIMARY KEY AUTOINCREMENT," +
				"name TEXT NOT NULL," +
				"description TEXT," +
				"image_url TEXT," +
				"created_at DATETIME DEFAULT CURRENT_TIMESTAMP," +
				"updated_at DATETIME DEFAULT CURRENT_TIMESTAMP" +
				")";
			
			// Create products table
			String createProducts = 
				"CREATE TABLE IF NOT EXISTS products (" +
				"id INTEGER PRIMARY KEY AUTOINCREMENT," +
				"name TEXT NOT NULL," +
				"description TEXT," +
				"price REAL NOT NULL CHECK (price >= 0)," +
				"stock_quantity INTEGER DEFAULT 0 CHECK (stock_quantity >= 0)," +
				"category_id INTEGER," +
				"image_url TEXT," +
				"created_at DATETIME DEFAULT CURRENT_TIMESTAMP," +
				"updated_at DATETIME DEFAULT CURRENT_TIMESTAMP," +
				"FOREIGN KEY (category_id) REFERENCES categories(id) ON DELETE SET NULL" +
				")";
			
			// Create orders table
			String createOrders = 
				"CREATE TABLE IF NOT EXISTS orders (" +
				"id INTEGER PRIMARY KEY AUTOINCREMENT," +
				"user_id INTEGER NOT NULL," +
				"total_amount REAL NOT NULL CHECK (total_amount >= 0)," +
				"status TEXT DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'CONFIRMED', 'SHIPPED', 'DELIVERED', 'CANCELLED'))," +
				"shipping_address TEXT," +
				"shipping_city TEXT," +
				"shipping_state TEXT," +
				"shipping_zip_code TEXT," +
				"created_at DATETIME DEFAULT CURRENT_TIMESTAMP," +
				"updated_at DATETIME DEFAULT CURRENT_TIMESTAMP," +
				"FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE" +
				")";
			
			// Create order items table
			String createOrderItems = 
				"CREATE TABLE IF NOT EXISTS order_items (" +
				"id INTEGER PRIMARY KEY AUTOINCREMENT," +
				"order_id INTEGER NOT NULL," +
				"product_id INTEGER NOT NULL," +
				"quantity INTEGER NOT NULL CHECK (quantity > 0)," +
				"unit_price REAL NOT NULL CHECK (unit_price >= 0)," +
				"created_at DATETIME DEFAULT CURRENT_TIMESTAMP," +
				"FOREIGN KEY (order_id) REFERENCES orders(id) ON DELETE CASCADE," +
				"FOREIGN KEY (product_id) REFERENCES products(id) ON DELETE CASCADE" +
				")";
			
			Statement stmt = conn.createStatement();
			stmt.execute(createUsers);
			stmt.execute(createCategories);
			stmt.execute(createProducts);
			// Perform migrations for new/changed columns
			migrateProductsTable(conn);
			stmt.execute(createOrders);
			migrateOrdersTable(conn);
			stmt.execute(createOrderItems);
			
			// Check if sample users exist, if not insert them
			ResultSet rs = stmt.executeQuery("SELECT COUNT(*) FROM users");
			if (rs.next() && rs.getInt(1) == 0) {
				System.out.println("Inserting sample users...");
				String insertUsers = 
					"INSERT INTO users (email, password, first_name, last_name, phone, country, role) VALUES " +
					"('admin@ecommerce.com', 'password123', 'Admin', 'User', '555-0100', 'USA', 'ADMIN'), " +
					"('customer@test.com', 'password123', 'John', 'Doe', '555-0101', 'USA', 'CUSTOMER'), " +
					"('jane.smith@email.com', 'password123', 'Jane', 'Smith', '555-0102', 'USA', 'CUSTOMER'), " +
					"('mike.johnson@email.com', 'password123', 'Mike', 'Johnson', '555-0103', 'USA', 'CUSTOMER')";
				
				stmt.execute(insertUsers);
				System.out.println("✓ Sample users inserted");
			}
			
			stmt.close();
			System.out.println("✓ Database tables initialized successfully");
			
		} catch (Exception e) {
			System.err.println("Error initializing database tables: " + e.getMessage());
			e.printStackTrace();
		}
	}

	private boolean testDatabaseConnection() {
		try (Connection conn = DatabaseUtil.getConnection()) {
			return conn != null && !conn.isClosed();
		} catch (Exception e) {
			System.err.println("Database connection failed: " + e.getMessage());
			return false;
		}
	}

	private void showDatabaseError() {
		javafx.scene.control.Alert alert = new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.ERROR);
		alert.setTitle("Database Error");
		alert.setHeaderText(null);
		alert.setContentText("Failed to connect to the database. Please check your configuration.");
		alert.showAndWait();
	}

	private void normalizeProductImageUrls() {
		try {
			ProductDAO productDAO = new ProductDAO();
			java.util.List<Product> products = productDAO.findAll();
			ClassLoader cl = getClass().getClassLoader();
			for (Product p : products) {
				String url = p.getImageUrl();
				if (url == null || url.isBlank()) continue;
				String nameOnly = url.replace('\\', '/');
				int lastSlash = nameOnly.lastIndexOf('/');
				if (lastSlash >= 0) nameOnly = nameOnly.substring(lastSlash + 1);
				String canonical = "/images/products/" + nameOnly;
				if (cl.getResource(canonical.startsWith("/") ? canonical.substring(1) : canonical) != null) {
					if (!canonical.equals(p.getImageUrl())) {
						productDAO.updateImageUrl(p.getId(), canonical);
					}
				}
			}
		} catch (Exception e) {
			System.out.println("Image URL normalization skipped: " + e.getMessage());
		}
	}

	public static Stage getPrimaryStage() {
		return primaryStage;
	}

	public static User getCurrentUser() {
		return currentUser;
	}

	public static void setCurrentUser(User user) {
		currentUser = user;
	}
} 