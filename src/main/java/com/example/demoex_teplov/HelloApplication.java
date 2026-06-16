package com.example.demoex_teplov;

import javafx.application.Application;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.math.BigDecimal;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.Date;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

public class HelloApplication extends Application {
    private Stage stage;
    private AppUser currentUser;
    private VBox productsBox;
    private VBox ordersBox;
    private TextField searchField;
    private ComboBox<String> supplierBox;
    private ComboBox<String> sortBox;
    private final List<Product> products = new ArrayList<>();
    private final List<OrderView> orders = new ArrayList<>();
    private Stage productEditStage;
    private Stage orderEditStage;

    @Override
    public void start(Stage stage) {
        this.stage = stage;
        URL icon = HelloApplication.class.getResource("images/Icon.png");
        if (icon != null) {
            stage.getIcons().add(new Image(icon.toExternalForm()));
        }
        showLogin();
    }

    private void showLogin() {
        VBox root = new VBox(12);
        root.setAlignment(Pos.CENTER);
        root.setPadding(new Insets(30));

        ImageView logo = imageView("images/Icon.png", 120, 120);
        Label title = new Label("ООО \"Обувь\"");
        title.setStyle("-fx-font-size: 28px; -fx-font-weight: bold;");
        TextField loginField = new TextField();
        loginField.setPromptText("Логин");
        loginField.setMaxWidth(260);
        PasswordField passwordField = new PasswordField();
        passwordField.setPromptText("Пароль");
        passwordField.setMaxWidth(260);
        Label errorLabel = new Label();
        errorLabel.setTextFill(Color.RED);

        Button loginButton = new Button("Войти");
        loginButton.getStyleClass().add("accent-button");
        Button guestButton = new Button("Войти как гость");

        loginButton.setOnAction(e -> {
            try {
                AppUser user = Db.login(loginField.getText(), passwordField.getText());
                if (user == null) {
                    errorLabel.setText("Неверный логин или пароль");
                } else {
                    currentUser = user;
                    showProducts();
                }
            } catch (SQLException ex) {
                errorLabel.setText("Нет подключения к базе данных");
            }
        });
        guestButton.setOnAction(e -> {
            currentUser = new AppUser(0, "Гость", "Гость");
            showProducts();
        });

        root.getChildren().addAll(logo, title, loginField, passwordField, loginButton, guestButton, errorLabel);
        setScene(root, "Вход");
    }

    private void showProducts() {
        BorderPane root = page("Товары");
        VBox content = new VBox(10);
        content.setPadding(new Insets(10));

        if (canFilter()) {
            searchField = new TextField();
            searchField.setPromptText("Поиск");
            supplierBox = new ComboBox<>();
            sortBox = new ComboBox<>(FXCollections.observableArrayList("Без сортировки", "Количество ↑", "Количество ↓"));
            sortBox.setValue("Без сортировки");
            Button ordersButton = new Button("Заказы");
            ordersButton.setOnAction(e -> showOrders());
            HBox controls = new HBox(10, searchField, supplierBox, sortBox, ordersButton);
            controls.setAlignment(Pos.CENTER_LEFT);
            if (isAdmin()) {
                Button addButton = new Button("Добавить товар");
                addButton.getStyleClass().add("accent-button");
                addButton.setOnAction(e -> showProductForm(null));
                controls.getChildren().add(addButton);
            }
            searchField.textProperty().addListener((a, b, c) -> renderProducts());
            supplierBox.valueProperty().addListener((a, b, c) -> renderProducts());
            sortBox.valueProperty().addListener((a, b, c) -> renderProducts());
            content.getChildren().add(controls);
        } else {
            searchField = null;
            supplierBox = null;
            sortBox = null;
        }

        productsBox = new VBox(8);
        ScrollPane scroll = new ScrollPane(productsBox);
        scroll.setFitToWidth(true);
        VBox.setVgrow(scroll, Priority.ALWAYS);
        content.getChildren().add(scroll);
        root.setCenter(content);
        setScene(root, "Товары");
        refreshProducts();
    }

    private BorderPane page(String title) {
        BorderPane root = new BorderPane();
        HBox top = new HBox(10);
        top.getStyleClass().add("top");
        top.setAlignment(Pos.CENTER_LEFT);
        Label titleLabel = new Label(title);
        titleLabel.setStyle("-fx-font-size: 22px; -fx-font-weight: bold;");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        Label userLabel = new Label(currentUser == null ? "" : currentUser.fullName);
        Button exitButton = new Button("Выход");
        exitButton.setOnAction(e -> showLogin());
        top.getChildren().addAll(imageView("images/Icon.png", 40, 40), titleLabel, spacer, userLabel, exitButton);
        root.setTop(top);
        return root;
    }

    private void refreshProducts() {
        try {
            products.clear();
            products.addAll(Db.products());
            fillSupplierBox();
            renderProducts();
        } catch (SQLException ex) {
            productsBox.getChildren().setAll(new Label("Ошибка загрузки товаров"));
        }
    }

    private void fillSupplierBox() throws SQLException {
        if (supplierBox == null) {
            return;
        }
        String old = supplierBox.getValue();
        List<String> values = new ArrayList<>();
        values.add("Все поставщики");
        values.addAll(Db.names("suppliers"));
        supplierBox.setItems(FXCollections.observableArrayList(values));
        supplierBox.setValue(values.contains(old) ? old : "Все поставщики");
    }

    private void renderProducts() {
        if (productsBox == null) {
            return;
        }
        String text = searchField == null ? "" : searchField.getText().toLowerCase(Locale.ROOT).trim();
        String supplier = supplierBox == null ? "Все поставщики" : supplierBox.getValue();
        String sort = sortBox == null ? "Без сортировки" : sortBox.getValue();

        List<Product> view = products.stream()
                .filter(p -> text.isEmpty() || p.text().contains(text))
                .filter(p -> supplier == null || supplier.equals("Все поставщики") || p.supplier.equals(supplier))
                .toList();
        if ("Количество ↑".equals(sort)) {
            view = view.stream().sorted(Comparator.comparingInt(p -> p.quantity)).toList();
        }
        if ("Количество ↓".equals(sort)) {
            view = view.stream().sorted(Comparator.comparingInt((Product p) -> p.quantity).reversed()).toList();
        }

        productsBox.getChildren().clear();
        for (Product product : view) {
            productsBox.getChildren().add(productCard(product));
        }
    }

    private Node productCard(Product product) {
        HBox card = new HBox(10);
        card.getStyleClass().add("card");
        card.setAlignment(Pos.CENTER_LEFT);
        String bg = "white";
        if (product.quantity <= 0) {
            bg = "#ADD8E6";
        } else if (product.discount > 15) {
            bg = "#2E8B57";
        }
        card.setStyle("-fx-background-color: " + bg + "; -fx-border-color: black; -fx-border-width: 2; -fx-padding: 10;");

        ImageView photo = imageView(product.imagePath, 140, 110);
        StackPaneLike photoBox = new StackPaneLike(photo);
        VBox info = new VBox(4);
        Label name = new Label(product.category + " | " + product.name);
        name.setStyle("-fx-font-weight: bold;");
        Label desc = new Label("Описание товара: " + product.description);
        desc.setWrapText(true);
        Label manufacturer = new Label("Производитель: " + product.manufacturer);
        Label supplier = new Label("Поставщик: " + product.supplier);
        Label unit = new Label("Единица измерения: " + product.unit);
        Label quantity = new Label("Количество на складе: " + product.quantity);
        info.getChildren().addAll(name, desc, manufacturer, supplier, priceLine(product), unit, quantity);
        HBox.setHgrow(info, Priority.ALWAYS);

        Label discount = new Label(product.discount + "%");
        discount.setAlignment(Pos.CENTER);
        discount.setMinSize(120, 110);
        discount.setStyle("-fx-border-color: black; -fx-border-width: 2; -fx-font-weight: bold;");
        card.getChildren().addAll(photoBox, info, discount);
        if (isAdmin()) {
            card.setOnMouseClicked(e -> showProductForm(product));
        }
        return card;
    }

    private Node priceLine(Product product) {
        if (product.discount <= 0) {
            return new Label("Цена: " + money(product.price));
        }
        Text label = new Text("Цена: ");
        Text oldPrice = new Text(money(product.price));
        oldPrice.setStrikethrough(true);
        oldPrice.setFill(Color.RED);
        double newPrice = product.price * (100 - product.discount) / 100.0;
        Text newPriceText = new Text("  " + money(newPrice));
        return new TextFlow(label, oldPrice, newPriceText);
    }

    private void showProductForm(Product product) {
        if (productEditStage != null && productEditStage.isShowing()) {
            productEditStage.toFront();
            return;
        }
        boolean edit = product != null;
        Stage form = new Stage();
        productEditStage = form;
        form.initOwner(stage);
        form.setTitle(edit ? "Редактирование товара" : "Добавление товара");

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(8);
        grid.setPadding(new Insets(12));

        ImageView photo = imageView(edit ? product.imagePath : "images/picture.png", 140, 100);
        final String[] imagePath = {edit ? product.imagePath : "images/picture.png"};
        final String[] newImagePath = {null};
        Button photoButton = new Button("Выбрать фото");
        photoButton.setOnAction(e -> {
            FileChooser chooser = new FileChooser();
            chooser.setTitle("Фото товара");
            File file = chooser.showOpenDialog(form);
            if (file != null) {
                try {
                    imagePath[0] = saveProductImage(file);
                    newImagePath[0] = imagePath[0];
                    photo.setImage(loadImage(imagePath[0], 140, 100));
                } catch (IOException ex) {
                    alert("Ошибка", "Не удалось сохранить изображение");
                }
            }
        });

        TextField idField = new TextField(edit ? String.valueOf(product.id) : "");
        idField.setEditable(false);
        TextField nameField = new TextField(edit ? product.name : "");
        ComboBox<String> categoryBox = new ComboBox<>(FXCollections.observableArrayList(loadNames("categories")));
        categoryBox.setValue(edit ? product.category : first(categoryBox));
        TextArea descriptionField = new TextArea(edit ? product.description : "");
        descriptionField.setPrefRowCount(3);
        ComboBox<String> manufacturerBox = new ComboBox<>(FXCollections.observableArrayList(loadNames("manufacturers")));
        manufacturerBox.setValue(edit ? product.manufacturer : first(manufacturerBox));
        TextField supplierField = new TextField(edit ? product.supplier : "");
        TextField priceField = new TextField(edit ? String.valueOf(product.price) : "0");
        TextField unitField = new TextField(edit ? product.unit : "шт.");
        TextField quantityField = new TextField(edit ? String.valueOf(product.quantity) : "0");
        TextField discountField = new TextField(edit ? String.valueOf(product.discount) : "0");

        int row = 0;
        if (edit) {
            addRow(grid, row++, "ID", idField);
        }
        addRow(grid, row++, "Фото", new VBox(5, photo, photoButton));
        addRow(grid, row++, "Наименование", nameField);
        addRow(grid, row++, "Категория", categoryBox);
        addRow(grid, row++, "Описание", descriptionField);
        addRow(grid, row++, "Производитель", manufacturerBox);
        addRow(grid, row++, "Поставщик", supplierField);
        addRow(grid, row++, "Цена", priceField);
        addRow(grid, row++, "Единица", unitField);
        addRow(grid, row++, "Количество", quantityField);
        addRow(grid, row++, "Скидка", discountField);

        Button saveButton = new Button("Сохранить");
        saveButton.getStyleClass().add("accent-button");
        Button cancelButton = new Button("Назад");
        cancelButton.setOnAction(e -> form.close());
        HBox buttons = new HBox(8, saveButton, cancelButton);
        if (edit) {
            Button deleteButton = new Button("Удалить");
            deleteButton.setOnAction(e -> deleteProduct(product, form));
            buttons.getChildren().add(deleteButton);
        }
        grid.add(buttons, 1, row);

        saveButton.setOnAction(e -> {
            try {
                Product saved = new Product(
                        edit ? product.id : 0,
                        edit ? product.article : "",
                        required(nameField.getText(), "Введите наименование"),
                        required(categoryBox.getValue(), "Выберите категорию"),
                        descriptionField.getText(),
                        required(manufacturerBox.getValue(), "Выберите производителя"),
                        required(supplierField.getText(), "Введите поставщика"),
                        parseMoney(priceField.getText()),
                        required(unitField.getText(), "Введите единицу измерения"),
                        parseInt(quantityField.getText(), "Количество должно быть числом"),
                        parseInt(discountField.getText(), "Скидка должна быть числом"),
                        imagePath[0]
                );
                if (saved.price < 0 || saved.quantity < 0 || saved.discount < 0 || saved.discount > 100) {
                    throw new IllegalArgumentException("Цена, количество и скидка заполнены неверно");
                }
                Db.saveProduct(saved);
                if (edit && newImagePath[0] != null && !Objects.equals(product.imagePath, newImagePath[0])) {
                    deleteLocalImage(product.imagePath);
                }
                form.close();
                refreshProducts();
            } catch (Exception ex) {
                alert("Ошибка", ex.getMessage());
            }
        });

        Scene scene = new Scene(grid, 560, 620);
        addCss(scene);
        form.setScene(scene);
        form.show();
    }

    private void deleteProduct(Product product, Stage form) {
        try {
            if (Db.productInOrders(product.id)) {
                alert("Удаление", "Товар присутствует в заказе, удалить нельзя");
                return;
            }
            if (confirm("Удалить товар?")) {
                Db.deleteProduct(product.id);
                deleteLocalImage(product.imagePath);
                form.close();
                refreshProducts();
            }
        } catch (SQLException ex) {
            alert("Ошибка", "Не удалось удалить товар");
        }
    }

    private void showOrders() {
        BorderPane root = page("Заказы");
        VBox content = new VBox(10);
        content.setPadding(new Insets(10));
        HBox controls = new HBox(10);
        Button backButton = new Button("Назад");
        backButton.setOnAction(e -> showProducts());
        controls.getChildren().add(backButton);
        if (isAdmin()) {
            Button addButton = new Button("Добавить заказ");
            addButton.getStyleClass().add("accent-button");
            addButton.setOnAction(e -> showOrderForm(null));
            controls.getChildren().add(addButton);
        }
        ordersBox = new VBox(8);
        ScrollPane scroll = new ScrollPane(ordersBox);
        scroll.setFitToWidth(true);
        VBox.setVgrow(scroll, Priority.ALWAYS);
        content.getChildren().addAll(controls, scroll);
        root.setCenter(content);
        setScene(root, "Заказы");
        refreshOrders();
    }

    private void refreshOrders() {
        try {
            orders.clear();
            orders.addAll(Db.orders());
            renderOrders();
        } catch (SQLException ex) {
            ordersBox.getChildren().setAll(new Label("Ошибка загрузки заказов"));
        }
    }

    private void renderOrders() {
        ordersBox.getChildren().clear();
        for (OrderView order : orders) {
            HBox card = new HBox(10);
            card.setAlignment(Pos.CENTER_LEFT);
            card.setStyle("-fx-background-color: white; -fx-border-color: black; -fx-border-width: 2; -fx-padding: 10;");
            VBox info = new VBox(4);
            Label article = new Label("Артикул заказа: " + order.articles);
            article.setStyle("-fx-font-weight: bold;");
            info.getChildren().addAll(
                    article,
                    new Label("Статус заказа: " + order.status),
                    new Label("Адрес пункта выдачи: " + order.address),
                    new Label("Дата заказа: " + order.orderDate)
            );
            HBox.setHgrow(info, Priority.ALWAYS);
            Label delivery = new Label("Дата доставки\n" + order.deliveryDate);
            delivery.setAlignment(Pos.CENTER);
            delivery.setMinSize(150, 90);
            delivery.setStyle("-fx-border-color: black; -fx-border-width: 2;");
            card.getChildren().addAll(info, delivery);
            if (isAdmin()) {
                card.setOnMouseClicked(e -> showOrderForm(order));
            }
            ordersBox.getChildren().add(card);
        }
    }

    private void showOrderForm(OrderView order) {
        if (orderEditStage != null && orderEditStage.isShowing()) {
            orderEditStage.toFront();
            return;
        }
        boolean edit = order != null;
        Stage form = new Stage();
        orderEditStage = form;
        form.initOwner(stage);
        form.setTitle(edit ? "Редактирование заказа" : "Добавление заказа");

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(8);
        grid.setPadding(new Insets(12));
        TextField articlesField = new TextField(edit ? order.articles : "");
        ComboBox<Item> statusBox = new ComboBox<>(FXCollections.observableArrayList(loadItems("statuses")));
        ComboBox<Item> pointBox = new ComboBox<>(FXCollections.observableArrayList(loadItems("points")));
        statusBox.setValue(edit ? find(statusBox.getItems(), order.statusId) : firstItem(statusBox));
        pointBox.setValue(edit ? find(pointBox.getItems(), order.pickupPointId) : firstItem(pointBox));
        DatePicker orderDate = new DatePicker(edit ? order.orderDate : LocalDate.now());
        DatePicker deliveryDate = new DatePicker(edit ? order.deliveryDate : LocalDate.now().plusDays(1));

        int row = 0;
        addRow(grid, row++, "Артикул", articlesField);
        addRow(grid, row++, "Статус", statusBox);
        addRow(grid, row++, "Пункт выдачи", pointBox);
        addRow(grid, row++, "Дата заказа", orderDate);
        addRow(grid, row++, "Дата выдачи", deliveryDate);

        Button saveButton = new Button("Сохранить");
        saveButton.getStyleClass().add("accent-button");
        Button cancelButton = new Button("Назад");
        cancelButton.setOnAction(e -> form.close());
        HBox buttons = new HBox(8, saveButton, cancelButton);
        if (edit) {
            Button deleteButton = new Button("Удалить");
            deleteButton.setOnAction(e -> {
                if (confirm("Удалить заказ?")) {
                    try {
                        Db.deleteOrder(order.id);
                        form.close();
                        refreshOrders();
                    } catch (SQLException ex) {
                        alert("Ошибка", "Не удалось удалить заказ");
                    }
                }
            });
            buttons.getChildren().add(deleteButton);
        }
        grid.add(buttons, 1, row);

        saveButton.setOnAction(e -> {
            try {
                List<OrderPart> parts = parseOrderParts(articlesField.getText());
                if (parts.isEmpty()) {
                    throw new IllegalArgumentException("Введите артикул товара");
                }
                OrderEdit editOrder = new OrderEdit(
                        edit ? order.id : 0,
                        requiredItem(statusBox.getValue(), "Выберите статус").id,
                        requiredItem(pointBox.getValue(), "Выберите пункт выдачи").id,
                        requiredDate(orderDate.getValue(), "Введите дату заказа"),
                        requiredDate(deliveryDate.getValue(), "Введите дату выдачи")
                );
                Db.saveOrder(editOrder, parts, currentUser.id);
                form.close();
                refreshOrders();
            } catch (Exception ex) {
                alert("Ошибка", ex.getMessage());
            }
        });

        Scene scene = new Scene(grid, 620, 300);
        addCss(scene);
        form.setScene(scene);
        form.show();
    }

    private List<OrderPart> parseOrderParts(String text) {
        List<OrderPart> parts = new ArrayList<>();
        String[] data = text.split(",");
        for (int i = 0; i < data.length; i += 2) {
            String article = data[i].trim();
            if (article.isEmpty()) {
                continue;
            }
            int quantity = 1;
            if (i + 1 < data.length) {
                try {
                    quantity = Integer.parseInt(data[i + 1].trim());
                } catch (NumberFormatException ignored) {
                    quantity = 1;
                }
            }
            parts.add(new OrderPart(article, quantity));
        }
        return parts;
    }

    private void setScene(Parent root, String title) {
        Scene scene = new Scene(root, 1000, 650);
        addCss(scene);
        stage.setTitle(title);
        stage.setScene(scene);
        stage.show();
    }

    private void addCss(Scene scene) {
        URL css = HelloApplication.class.getResource("style.css");
        if (css != null) {
            scene.getStylesheets().add(css.toExternalForm());
        }
    }

    private ImageView imageView(String path, double width, double height) {
        ImageView view = new ImageView(loadImage(path, width, height));
        view.setFitWidth(width);
        view.setFitHeight(height);
        view.setPreserveRatio(true);
        return view;
    }

    private Image loadImage(String path, double width, double height) {
        try {
            if (path != null) {
                Path file = Path.of(path);
                if (Files.exists(file)) {
                    return new Image(file.toUri().toString(), width, height, true, true);
                }
                URL url = HelloApplication.class.getResource(path);
                if (url != null) {
                    return new Image(url.toExternalForm(), width, height, true, true);
                }
            }
        } catch (Exception ignored) {
        }
        URL placeholder = HelloApplication.class.getResource("images/picture.png");
        return new Image(placeholder.toExternalForm(), width, height, true, true);
    }

    private String saveProductImage(File file) throws IOException {
        Files.createDirectories(Path.of("images"));
        BufferedImage source = ImageIO.read(file);
        if (source == null) {
            throw new IOException("bad image");
        }
        BufferedImage result = new BufferedImage(300, 200, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = result.createGraphics();
        g.drawImage(source, 0, 0, 300, 200, null);
        g.dispose();
        Path target = Path.of("images", "product_" + System.currentTimeMillis() + ".png");
        ImageIO.write(result, "png", target.toFile());
        return target.toString().replace("\\", "/");
    }

    private void deleteLocalImage(String path) {
        try {
            if (path != null && path.replace("\\", "/").startsWith("images/product_")) {
                Files.deleteIfExists(Path.of(path));
            }
        } catch (IOException ignored) {
        }
    }

    private void addRow(GridPane grid, int row, String label, Node node) {
        Label l = new Label(label);
        l.setMinWidth(130);
        grid.add(l, 0, row);
        grid.add(node, 1, row);
    }

    private List<String> loadNames(String name) {
        try {
            return Db.names(name);
        } catch (SQLException ex) {
            return new ArrayList<>();
        }
    }

    private List<Item> loadItems(String name) {
        try {
            return Db.items(name);
        } catch (SQLException ex) {
            return new ArrayList<>();
        }
    }

    private String first(ComboBox<String> box) {
        return box.getItems().isEmpty() ? "" : box.getItems().get(0);
    }

    private Item firstItem(ComboBox<Item> box) {
        return box.getItems().isEmpty() ? null : box.getItems().get(0);
    }

    private Item find(List<Item> items, int id) {
        return items.stream().filter(i -> i.id == id).findFirst().orElse(null);
    }

    private boolean isAdmin() {
        return currentUser != null && "Администратор".equals(currentUser.role);
    }

    private boolean canFilter() {
        return currentUser != null && ("Администратор".equals(currentUser.role) || "Менеджер".equals(currentUser.role));
    }

    private String required(String value, String message) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException(message);
        }
        return value.trim();
    }

    private Item requiredItem(Item item, String message) {
        if (item == null) {
            throw new IllegalArgumentException(message);
        }
        return item;
    }

    private LocalDate requiredDate(LocalDate date, String message) {
        if (date == null) {
            throw new IllegalArgumentException(message);
        }
        return date;
    }

    private int parseInt(String text, String message) {
        try {
            return Integer.parseInt(text.trim());
        } catch (Exception e) {
            throw new IllegalArgumentException(message);
        }
    }

    private double parseMoney(String text) {
        try {
            return Double.parseDouble(text.replace(",", ".").trim());
        } catch (Exception e) {
            throw new IllegalArgumentException("Цена должна быть числом");
        }
    }

    private String money(double value) {
        return String.format(Locale.US, "%.2f руб.", value);
    }

    private void alert(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }

    private boolean confirm(String text) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("Подтверждение");
        alert.setHeaderText(null);
        alert.setContentText(text);
        return alert.showAndWait().filter(b -> b == ButtonType.OK).isPresent();
    }

    public static void main(String[] args) {
        launch();
    }

    static class StackPaneLike extends Region {
        StackPaneLike(Node child) {
            setMinSize(150, 120);
            setMaxSize(150, 120);
            getStyleClass().add("photo-box");
            child.setLayoutX(5);
            child.setLayoutY(5);
            getChildren().add(child);
        }
    }

    static class AppUser {
        int id;
        String fullName;
        String role;

        AppUser(int id, String fullName, String role) {
            this.id = id;
            this.fullName = fullName;
            this.role = role;
        }
    }

    static class Product {
        int id;
        String article;
        String name;
        String category;
        String description;
        String manufacturer;
        String supplier;
        double price;
        String unit;
        int quantity;
        int discount;
        String imagePath;

        Product(int id, String article, String name, String category, String description,
                String manufacturer, String supplier, double price, String unit,
                int quantity, int discount, String imagePath) {
            this.id = id;
            this.article = article;
            this.name = name;
            this.category = category;
            this.description = description == null ? "" : description;
            this.manufacturer = manufacturer;
            this.supplier = supplier;
            this.price = price;
            this.unit = unit;
            this.quantity = quantity;
            this.discount = discount;
            this.imagePath = imagePath;
        }

        String text() {
            return String.join(" ", article, name, category, description, manufacturer, supplier, unit).toLowerCase(Locale.ROOT);
        }
    }

    static class Item {
        int id;
        String name;

        Item(int id, String name) {
            this.id = id;
            this.name = name;
        }

        @Override
        public String toString() {
            return name;
        }
    }

    static class OrderView {
        int id;
        String articles;
        String status;
        int statusId;
        String address;
        int pickupPointId;
        LocalDate orderDate;
        LocalDate deliveryDate;

        OrderView(int id, String articles, String status, int statusId, String address,
                  int pickupPointId, LocalDate orderDate, LocalDate deliveryDate) {
            this.id = id;
            this.articles = articles;
            this.status = status;
            this.statusId = statusId;
            this.address = address;
            this.pickupPointId = pickupPointId;
            this.orderDate = orderDate;
            this.deliveryDate = deliveryDate;
        }
    }

    static class OrderEdit {
        int id;
        int statusId;
        int pickupPointId;
        LocalDate orderDate;
        LocalDate deliveryDate;

        OrderEdit(int id, int statusId, int pickupPointId, LocalDate orderDate, LocalDate deliveryDate) {
            this.id = id;
            this.statusId = statusId;
            this.pickupPointId = pickupPointId;
            this.orderDate = orderDate;
            this.deliveryDate = deliveryDate;
        }
    }

    static class OrderPart {
        String article;
        int quantity;

        OrderPart(String article, int quantity) {
            this.article = article;
            this.quantity = quantity;
        }
    }

    static class Db {
        static String url = env("DB_URL", "jdbc:postgresql://localhost:5432/shoe_store");
        static String user = env("DB_USER", "postgres");
        static String password = env("DB_PASSWORD", "123522");

        static String env(String name, String def) {
            String value = System.getenv(name);
            return value == null || value.isBlank() ? def : value;
        }

        static Connection get() throws SQLException {
            return DriverManager.getConnection(url, user, password);
        }

        static AppUser login(String login, String password) throws SQLException {
            String sql = """
                    SELECT u.user_id, u.full_name, r.role_name
                    FROM app_users u JOIN roles r ON r.role_id = u.role_id
                    WHERE u.login = ? AND u.password = ?
                    """;
            try (Connection c = get(); PreparedStatement ps = c.prepareStatement(sql)) {
                ps.setString(1, login);
                ps.setString(2, password);
                ResultSet rs = ps.executeQuery();
                if (rs.next()) {
                    return new AppUser(rs.getInt(1), rs.getString(2), rs.getString(3));
                }
                return null;
            }
        }

        static List<Product> products() throws SQLException {
            String sql = """
                    SELECT p.product_id, p.article, p.name, c.category_name, p.description,
                    m.manufacturer_name, s.supplier_name, p.price, u.unit_name,
                    p.quantity, p.discount, p.image_path
                    FROM products p
                    JOIN categories c ON c.category_id = p.category_id
                    JOIN manufacturers m ON m.manufacturer_id = p.manufacturer_id
                    JOIN suppliers s ON s.supplier_id = p.supplier_id
                    JOIN units u ON u.unit_id = p.unit_id
                    ORDER BY p.product_id
                    """;
            List<Product> list = new ArrayList<>();
            try (Connection c = get(); Statement st = c.createStatement(); ResultSet rs = st.executeQuery(sql)) {
                while (rs.next()) {
                    BigDecimal price = rs.getBigDecimal("price");
                    list.add(new Product(
                            rs.getInt("product_id"),
                            rs.getString("article"),
                            rs.getString("name"),
                            rs.getString("category_name"),
                            rs.getString("description"),
                            rs.getString("manufacturer_name"),
                            rs.getString("supplier_name"),
                            price == null ? 0 : price.doubleValue(),
                            rs.getString("unit_name"),
                            rs.getInt("quantity"),
                            rs.getInt("discount"),
                            rs.getString("image_path")
                    ));
                }
            }
            return list;
        }

        static List<String> names(String kind) throws SQLException {
            String sql = switch (kind) {
                case "categories" -> "SELECT category_name FROM categories ORDER BY category_name";
                case "manufacturers" -> "SELECT manufacturer_name FROM manufacturers ORDER BY manufacturer_name";
                case "suppliers" -> "SELECT supplier_name FROM suppliers ORDER BY supplier_name";
                default -> throw new SQLException("bad list");
            };
            List<String> list = new ArrayList<>();
            try (Connection c = get(); Statement st = c.createStatement(); ResultSet rs = st.executeQuery(sql)) {
                while (rs.next()) {
                    list.add(rs.getString(1));
                }
            }
            return list;
        }

        static void saveProduct(Product p) throws SQLException {
            try (Connection c = get()) {
                c.setAutoCommit(false);
                int categoryId = getOrCreate(c, "category", p.category);
                int manufacturerId = getOrCreate(c, "manufacturer", p.manufacturer);
                int supplierId = getOrCreate(c, "supplier", p.supplier);
                int unitId = getOrCreate(c, "unit", p.unit);
                if (p.id == 0) {
                    int id = nextProductId(c);
                    String sql = """
                            INSERT INTO products(product_id, article, name, category_id, description,
                            manufacturer_id, supplier_id, price, unit_id, quantity, discount, image_path)
                            VALUES(?,?,?,?,?,?,?,?,?,?,?,?)
                            """;
                    try (PreparedStatement ps = c.prepareStatement(sql)) {
                        ps.setInt(1, id);
                        ps.setString(2, "NEW" + id);
                        fillProduct(ps, p, categoryId, manufacturerId, supplierId, unitId, 3);
                        ps.executeUpdate();
                    }
                } else {
                    String sql = """
                            UPDATE products SET name=?, category_id=?, description=?, manufacturer_id=?,
                            supplier_id=?, price=?, unit_id=?, quantity=?, discount=?, image_path=?
                            WHERE product_id=?
                            """;
                    try (PreparedStatement ps = c.prepareStatement(sql)) {
                        fillProduct(ps, p, categoryId, manufacturerId, supplierId, unitId, 1);
                        ps.setInt(11, p.id);
                        ps.executeUpdate();
                    }
                }
                try (Statement st = c.createStatement()) {
                    st.execute("SELECT setval(pg_get_serial_sequence('products','product_id'), (SELECT MAX(product_id) FROM products), true)");
                }
                c.commit();
            }
        }

        static void fillProduct(PreparedStatement ps, Product p, int categoryId, int manufacturerId,
                                int supplierId, int unitId, int start) throws SQLException {
            ps.setString(start, p.name);
            ps.setInt(start + 1, categoryId);
            ps.setString(start + 2, p.description);
            ps.setInt(start + 3, manufacturerId);
            ps.setInt(start + 4, supplierId);
            ps.setDouble(start + 5, p.price);
            ps.setInt(start + 6, unitId);
            ps.setInt(start + 7, p.quantity);
            ps.setInt(start + 8, p.discount);
            ps.setString(start + 9, p.imagePath);
        }

        static int nextProductId(Connection c) throws SQLException {
            try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery("SELECT COALESCE(MAX(product_id),0)+1 FROM products")) {
                rs.next();
                return rs.getInt(1);
            }
        }

        static int getOrCreate(Connection c, String kind, String value) throws SQLException {
            String table;
            String id;
            String name;
            if ("category".equals(kind)) {
                table = "categories";
                id = "category_id";
                name = "category_name";
            } else if ("manufacturer".equals(kind)) {
                table = "manufacturers";
                id = "manufacturer_id";
                name = "manufacturer_name";
            } else if ("supplier".equals(kind)) {
                table = "suppliers";
                id = "supplier_id";
                name = "supplier_name";
            } else {
                table = "units";
                id = "unit_id";
                name = "unit_name";
            }
            try (PreparedStatement ps = c.prepareStatement("SELECT " + id + " FROM " + table + " WHERE " + name + "=?")) {
                ps.setString(1, value);
                ResultSet rs = ps.executeQuery();
                if (rs.next()) {
                    return rs.getInt(1);
                }
            }
            try (PreparedStatement ps = c.prepareStatement("INSERT INTO " + table + "(" + name + ") VALUES(?) RETURNING " + id)) {
                ps.setString(1, value);
                ResultSet rs = ps.executeQuery();
                rs.next();
                return rs.getInt(1);
            }
        }

        static boolean productInOrders(int id) throws SQLException {
            try (Connection c = get(); PreparedStatement ps = c.prepareStatement("SELECT COUNT(*) FROM order_items WHERE product_id=?")) {
                ps.setInt(1, id);
                ResultSet rs = ps.executeQuery();
                rs.next();
                return rs.getInt(1) > 0;
            }
        }

        static void deleteProduct(int id) throws SQLException {
            try (Connection c = get(); PreparedStatement ps = c.prepareStatement("DELETE FROM products WHERE product_id=?")) {
                ps.setInt(1, id);
                ps.executeUpdate();
            }
        }

        static List<Item> items(String kind) throws SQLException {
            String sql = "statuses".equals(kind)
                    ? "SELECT status_id, status_name FROM order_statuses ORDER BY status_name"
                    : "SELECT pickup_point_id, address FROM pickup_points ORDER BY pickup_point_id";
            List<Item> list = new ArrayList<>();
            try (Connection c = get(); Statement st = c.createStatement(); ResultSet rs = st.executeQuery(sql)) {
                while (rs.next()) {
                    list.add(new Item(rs.getInt(1), rs.getString(2)));
                }
            }
            return list;
        }

        static List<OrderView> orders() throws SQLException {
            String sql = """
                    SELECT o.order_id,
                    COALESCE(string_agg(p.article || ', ' || oi.quantity, ', ' ORDER BY p.article), '') AS articles,
                    os.status_name, os.status_id, pp.address, pp.pickup_point_id,
                    o.order_date, o.delivery_date
                    FROM orders o
                    JOIN order_statuses os ON os.status_id = o.status_id
                    LEFT JOIN pickup_points pp ON pp.pickup_point_id = o.pickup_point_id
                    LEFT JOIN order_items oi ON oi.order_id = o.order_id
                    LEFT JOIN products p ON p.product_id = oi.product_id
                    GROUP BY o.order_id, os.status_name, os.status_id, pp.address, pp.pickup_point_id, o.order_date, o.delivery_date
                    ORDER BY o.order_id
                    """;
            List<OrderView> list = new ArrayList<>();
            try (Connection c = get(); Statement st = c.createStatement(); ResultSet rs = st.executeQuery(sql)) {
                while (rs.next()) {
                    Date orderDate = rs.getDate("order_date");
                    Date deliveryDate = rs.getDate("delivery_date");
                    list.add(new OrderView(
                            rs.getInt("order_id"),
                            rs.getString("articles"),
                            rs.getString("status_name"),
                            rs.getInt("status_id"),
                            rs.getString("address"),
                            rs.getInt("pickup_point_id"),
                            orderDate == null ? null : orderDate.toLocalDate(),
                            deliveryDate == null ? null : deliveryDate.toLocalDate()
                    ));
                }
            }
            return list;
        }

        static void saveOrder(OrderEdit order, List<OrderPart> parts, int userId) throws SQLException {
            try (Connection c = get()) {
                c.setAutoCommit(false);
                int orderId = order.id;
                if (orderId == 0) {
                    String sql = "INSERT INTO orders(status_id, pickup_point_id, user_id, order_date, delivery_date) VALUES(?,?,?,?,?) RETURNING order_id";
                    try (PreparedStatement ps = c.prepareStatement(sql)) {
                        ps.setInt(1, order.statusId);
                        ps.setInt(2, order.pickupPointId);
                        if (userId > 0) {
                            ps.setInt(3, userId);
                        } else {
                            ps.setObject(3, null);
                        }
                        ps.setDate(4, Date.valueOf(order.orderDate));
                        ps.setDate(5, Date.valueOf(order.deliveryDate));
                        ResultSet rs = ps.executeQuery();
                        rs.next();
                        orderId = rs.getInt(1);
                    }
                } else {
                    String sql = "UPDATE orders SET status_id=?, pickup_point_id=?, order_date=?, delivery_date=? WHERE order_id=?";
                    try (PreparedStatement ps = c.prepareStatement(sql)) {
                        ps.setInt(1, order.statusId);
                        ps.setInt(2, order.pickupPointId);
                        ps.setDate(3, Date.valueOf(order.orderDate));
                        ps.setDate(4, Date.valueOf(order.deliveryDate));
                        ps.setInt(5, orderId);
                        ps.executeUpdate();
                    }
                    try (PreparedStatement ps = c.prepareStatement("DELETE FROM order_items WHERE order_id=?")) {
                        ps.setInt(1, orderId);
                        ps.executeUpdate();
                    }
                }
                try (PreparedStatement find = c.prepareStatement("SELECT product_id FROM products WHERE article=?");
                     PreparedStatement add = c.prepareStatement("INSERT INTO order_items(order_id, product_id, quantity) VALUES(?,?,?)")) {
                    for (OrderPart part : parts) {
                        find.setString(1, part.article);
                        ResultSet rs = find.executeQuery();
                        if (!rs.next()) {
                            throw new SQLException("Не найден артикул " + part.article);
                        }
                        add.setInt(1, orderId);
                        add.setInt(2, rs.getInt(1));
                        add.setInt(3, Math.max(1, part.quantity));
                        add.executeUpdate();
                    }
                }
                c.commit();
            }
        }

        static void deleteOrder(int id) throws SQLException {
            try (Connection c = get(); PreparedStatement ps = c.prepareStatement("DELETE FROM orders WHERE order_id=?")) {
                ps.setInt(1, id);
                ps.executeUpdate();
            }
        }
    }
}
