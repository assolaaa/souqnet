package com.market.view;

import com.market.model.*;
import com.market.util.*;
import javafx.beans.property.SimpleStringProperty;
import javafx.geometry.*;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;

import java.util.*;
import java.util.stream.Collectors;

public class RetailerPages {

    private static final String ACCENT = "#a78bfa";
    static final List<CartEntry> CART = new ArrayList<>();

    // مرجع مشترك لتحديث السلة فورياً من أي مكان (إصلاح مشكلة التأخر)
    private static Runnable cartRefresher = null;
    private static Label    cartCountLblRef = null;

    public static class CartEntry {
        public Product product; public int qty;
        CartEntry(Product p, int q) { product=p; qty=q; }
    }

    // ══════════════════════════════════════════════════════════
    //  فواتيري (الرئيسية)
    // ══════════════════════════════════════════════════════════
    public static ScrollPane dashboardPage() {
        String uid=Session.get().username, name=Session.getName();
        VBox page=new VBox(0); page.setStyle("-fx-background-color:"+ThemeManager.BG()+";");

        HBox topBar=new HBox(12); topBar.setPadding(new Insets(14,20,14,20)); topBar.setAlignment(Pos.CENTER_LEFT);
        topBar.setStyle("-fx-background-color:"+ThemeManager.BG2()+";-fx-border-color:"+ThemeManager.BORDER()+";-fx-border-width:0 0 1 0;");
        topBar.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
        Label title=new Label("🧾 فواتيري"); title.setStyle("-fx-font-size:18px;-fx-font-weight:bold;-fx-text-fill:"+ThemeManager.TEXT1()+";");
        TextField sf=new TextField(); sf.setPromptText("🔍 ابحث عن فاتورة أو تاجر..."); sf.setPrefWidth(220); sf.setPrefHeight(36); sf.setStyle(ThemeManager.fieldStyle());
        Region sp=new Region(); HBox.setHgrow(sp, Priority.ALWAYS);
        topBar.getChildren().addAll(title,sp,sf);

        // ✅ إصلاح Realtime: كل عملية refresh تقرأ SharedData.invoices مباشرة (لا cache محلي)
        HBox kpis=new HBox(14); kpis.setPadding(new Insets(14,20,0,20)); kpis.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);

        // جدول الفواتير مع عرض
        TableView<Invoice> tbl=styledTable(); tbl.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        TableColumn<Invoice,Void> viewCol=new TableColumn<>("عرض");
        viewCol.setCellFactory(c->new TableCell<>(){final Button btn=new Button("👁");{btn.setStyle("-fx-background-color:"+ACCENT+"22;-fx-text-fill:"+ACCENT+";-fx-background-radius:6;-fx-padding:4 8;-fx-cursor:hand;");btn.setOnAction(e->{Invoice inv=getTableRow().getItem();if(inv!=null)RetailerView.content.getChildren().setAll(invoiceDetailPage(inv));});}@Override protected void updateItem(Void v,boolean e){super.updateItem(v,e);setGraphic(e?null:btn);}});
        tbl.getColumns().addAll(col("رقم الفاتورة",i->i.id),col("التاجر",i->i.fromName),col("المبلغ",i->String.format("%.2f دج",i.amount)),col("الحالة",i->i.status),col("التاريخ",i->i.date),viewCol);

        // ✅ Runnable يقرأ البيانات الحية من SharedData في كل مرة
        Runnable r=()->{
            java.util.List<Invoice> live=SharedData.invoices.stream().filter(i->i.toName.equals(name)).collect(java.util.stream.Collectors.toList());
            double total=live.stream().mapToDouble(i->i.amount).sum();
            kpis.getChildren().setAll(kpiCard("🧾","إجمالي الفواتير",String.valueOf(live.size()),ACCENT),kpiCard("💰","إجمالي المشتريات",String.format("%.2f دج",total),"#4d9fff"),kpiCard("🛒","في السلة",String.valueOf(CART.size()),"#fb923c"));
            String kw=sf.getText().trim().toLowerCase();
            tbl.getItems().clear();
            live.stream().filter(i->kw.isEmpty()||i.id.toLowerCase().contains(kw)||i.fromName.toLowerCase().contains(kw)).sorted((a,b)->b.id.compareTo(a.id)).forEach(tbl.getItems()::add);
        };
        r.run(); sf.textProperty().addListener((o,v,n)->r.run());

        // ✅ Realtime: تحديث فوري عند وصول فواتير أو طلبات جديدة من أي جهاز
        Runnable dataListener = () -> javafx.application.Platform.runLater(r);
        SharedData.addDataUpdateListener(dataListener);
        tbl.sceneProperty().addListener((obs, oldS, newS) -> {
            if (newS == null) SharedData.removeDataUpdateListener(dataListener);
        });

        Region gap = new Region(); gap.setPrefHeight(12);
        page.getChildren().addAll(topBar,kpis,gap,card(tbl));
        return scroll(page);
    }

    // ── تفاصيل فاتورة (نفس شكل فاتورة الناقل) ───────────────
    static ScrollPane invoiceDetailPage(Invoice inv) {
        VBox page = new VBox(20);
        page.setPadding(new Insets(32));
        page.setStyle("-fx-background-color:" + ThemeManager.BG() + ";");
        page.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);

        Button backBtn = new Button("← رجوع");
        backBtn.setStyle("-fx-background-color:" + ThemeManager.BG3() + ";-fx-text-fill:" + ThemeManager.TEXT1() + ";-fx-background-radius:8;-fx-padding:7 14;-fx-cursor:hand;");
        backBtn.setOnAction(e -> RetailerView.content.getChildren().setAll(dashboardPage()));

        // بطاقة الفاتورة — نفس شكل فاتورة الناقل
        VBox invCard = new VBox(16);
        invCard.setPadding(new Insets(28));
        invCard.setStyle(ThemeManager.cardStyle() + "-fx-border-color:" + ACCENT + "55;-fx-border-width:1;");

        // ─ العنوان
        Label invTitle = new Label("🧾 فاتورة تاجر التجزئة");
        invTitle.setStyle("-fx-font-size:20px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";");

        Label invId = new Label("رقم الفاتورة: " + inv.id + "   |   " + inv.date);
        invId.setStyle("-fx-font-size:12px;-fx-text-fill:" + ThemeManager.TEXT2() + ";");

        // ─ الأطراف
        HBox parties = new HBox(40);
        parties.getChildren().addAll(
            new VBox(4,
                lbl("من:", ThemeManager.TEXT2(), 11),
                lbl(inv.fromName, ThemeManager.TEXT1(), 15),
                lbl("تاجر الجملة", ThemeManager.TEXT2(), 11)
            ),
            new VBox(4,
                lbl("إلى:", ThemeManager.TEXT2(), 11),
                lbl(inv.toName, ThemeManager.TEXT1(), 15),
                lbl("تاجر التجزئة", ThemeManager.TEXT2(), 11)
            )
        );

        // ─ تفاصيل المنتجات
        Order relOrder = null;
        if (inv.relatedOrderId != null)
            relOrder = SharedData.orders.stream()
                .filter(o -> o.id.equals(inv.relatedOrderId))
                .findFirst().orElse(null);

        VBox details = new VBox(8);
        details.setStyle("-fx-border-color:" + ThemeManager.BORDER() + ";-fx-border-width:1 0 0 0;-fx-padding:12 0 0 0;");

        if (relOrder != null && !relOrder.items.isEmpty()) {
            details.getChildren().add(lbl("📦 تفاصيل المنتجات المشتراة:", ThemeManager.TEXT2(), 12));
            for (Order.OrderItem oi : relOrder.items) {
                HBox row = new HBox();
                Label n = new Label(oi.productName + " — " + oi.quantity + " صندوق × " + String.format("%.2f دج/صندوق", oi.price));
                n.setStyle("-fx-text-fill:" + ThemeManager.TEXT1() + ";");
                Region sp2 = new Region(); HBox.setHgrow(sp2, Priority.ALWAYS);
                Label v = new Label(String.format("%.2f دج", oi.price * oi.quantity));
                v.setStyle("-fx-text-fill:" + ThemeManager.TEXT1() + ";-fx-font-weight:bold;");
                row.getChildren().addAll(n, sp2, v);
                details.getChildren().add(row);
            }
            details.getChildren().add(new Separator());
        }

        // ─ الإجمالي
        HBox totalRow = new HBox();
        totalRow.setStyle("-fx-border-color:" + ACCENT + "44;-fx-border-width:1 0 0 0;-fx-padding:12 0 0 0;");
        Label tl = new Label("إجمالي الفاتورة:");
        tl.setStyle("-fx-font-size:15px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";");
        Region sp3 = new Region(); HBox.setHgrow(sp3, Priority.ALWAYS);
        Label tv = new Label(String.format("%.2f دج", inv.amount));
        tv.setStyle("-fx-font-size:20px;-fx-font-weight:bold;-fx-text-fill:" + ACCENT + ";");
        totalRow.getChildren().addAll(tl, sp3, tv);

        // ─ شارة الحالة + زر PDF
        String statusColor = inv.status.equals("مدفوعة") ? "#00e5a0" : "#fb923c";
        Label statusBadge = new Label(inv.status.equals("مدفوعة") ? "✅ " + inv.status : "⏳ " + inv.status);
        statusBadge.setStyle("-fx-background-color:" + statusColor + "22;-fx-text-fill:" + statusColor +
            ";-fx-font-size:13px;-fx-font-weight:bold;-fx-padding:4 12;-fx-background-radius:8;");

        Order relOrderFinal = relOrder;
        Button pdfBtn = new Button("  تصدير PDF");
        pdfBtn.setGraphic(IkonHelper.icon("fas-file-pdf", 14, ACCENT));
        pdfBtn.setStyle("-fx-background-color:" + ACCENT + "22;-fx-text-fill:" + ACCENT +
            ";-fx-font-size:12px;-fx-font-weight:bold;-fx-background-radius:8;-fx-padding:8 16;" +
            "-fx-cursor:hand;-fx-border-color:" + ACCENT + "55;-fx-border-radius:8;-fx-border-width:1;");
        pdfBtn.setOnMouseEntered(e -> pdfBtn.setStyle("-fx-background-color:" + ACCENT + "33;-fx-text-fill:" + ACCENT +
            ";-fx-font-size:12px;-fx-font-weight:bold;-fx-background-radius:8;-fx-padding:8 16;" +
            "-fx-cursor:hand;-fx-border-color:" + ACCENT + ";-fx-border-radius:8;-fx-border-width:1;"));
        pdfBtn.setOnMouseExited(e -> pdfBtn.setStyle("-fx-background-color:" + ACCENT + "22;-fx-text-fill:" + ACCENT +
            ";-fx-font-size:12px;-fx-font-weight:bold;-fx-background-radius:8;-fx-padding:8 16;" +
            "-fx-cursor:hand;-fx-border-color:" + ACCENT + "55;-fx-border-radius:8;-fx-border-width:1;"));
        pdfBtn.setOnAction(e -> {
            try {
                com.market.util.InvoiceExporter.exportRetailerInvoice(inv, relOrderFinal);
                javafx.scene.control.Alert ok = new javafx.scene.control.Alert(
                    javafx.scene.control.Alert.AlertType.INFORMATION);
                ok.setTitle("تصدير PDF"); ok.setHeaderText("✅ تم فتح الفاتورة");
                ok.setContentText("لحفظها كـ PDF:\n1. اضغط Ctrl+P\n2. اختر «حفظ كـ PDF»\n\n📁 " +
                    com.market.util.ReportExporter.getOutputDirPath());
                ok.showAndWait();
            } catch (Exception ex) {
                javafx.scene.control.Alert err = new javafx.scene.control.Alert(
                    javafx.scene.control.Alert.AlertType.ERROR);
                err.setHeaderText("❌ فشل التصدير: " + ex.getMessage()); err.showAndWait();
            }
        });

        HBox actionRow = new HBox(12, statusBadge, new Region(), pdfBtn);
        HBox.setHgrow(actionRow.getChildren().get(1), Priority.ALWAYS);

        invCard.getChildren().addAll(invTitle, invId, new Separator(), parties, details, totalRow, actionRow);
        page.getChildren().addAll(backBtn, invCard);
        return scroll(page);
    }

    // ══════════════════════════════════════════════════════════
    //  تصفح المنتجات — السلة تبقى مفتوحة
    // ══════════════════════════════════════════════════════════
    // الحالة المشتركة للسلة — نحتاج نتذكر إذا كانت مفتوحة
    private static boolean cartOpen = false;

    public static ScrollPane browsePage() {
        return buildBrowseWithCart(null, null, null);
    }

    private static ScrollPane buildBrowseWithCart(TextField savedSearch, ToggleGroup savedTg, String savedSel) {
        // الحاوية الرئيسية
        HBox mainLayout = new HBox();
        mainLayout.setStyle("-fx-background-color:"+ThemeManager.BG()+";");

        // ── الجانب الأيسر: تصفح المنتجات ──
        VBox leftSide = new VBox(0); HBox.setHgrow(leftSide, Priority.ALWAYS);

        // ── الصف الأول: عنوان + زر تغيير السوق (متوازيان) ──
        HBox topBar=new HBox(12); topBar.setPadding(new Insets(14,20,10,20)); topBar.setAlignment(Pos.CENTER_RIGHT);
        topBar.setStyle("-fx-background-color:"+ThemeManager.BG2()+";-fx-border-color:"+ThemeManager.BORDER()+";-fx-border-width:0 0 0 0;");
        topBar.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);

        // عنوان الصفحة
        Label title=new Label("🛍 تصفح المنتجات"); title.setStyle("-fx-font-size:18px;-fx-font-weight:bold;-fx-text-fill:"+ThemeManager.TEXT1()+";");

        // مساحة مرنة
        Region sp2=new Region(); HBox.setHgrow(sp2, Priority.ALWAYS);

        // زر تغيير السوق — في نفس الصف مع العنوان
        Button backToMarketBtn = new Button("تغيير السوق");
        backToMarketBtn.setGraphic(IkonHelper.icon("fas-arrow-right", 13, ACCENT));
        backToMarketBtn.setPrefHeight(38);
        backToMarketBtn.setStyle(
            "-fx-background-color:" + ACCENT + "18;-fx-text-fill:" + ACCENT + ";" +
            "-fx-border-color:" + ACCENT + "55;-fx-border-radius:10;-fx-background-radius:10;" +
            "-fx-border-width:1.5;-fx-font-size:12px;-fx-font-weight:bold;" +
            "-fx-padding:0 14;-fx-cursor:hand;"
        );
        backToMarketBtn.setOnMouseEntered(e->backToMarketBtn.setStyle("-fx-background-color:"+ACCENT+"30;-fx-text-fill:"+ACCENT+";-fx-border-color:"+ACCENT+";-fx-border-radius:10;-fx-background-radius:10;-fx-border-width:2;-fx-font-size:12px;-fx-font-weight:bold;-fx-padding:0 14;-fx-cursor:hand;"));
        backToMarketBtn.setOnMouseExited(e->backToMarketBtn.setStyle("-fx-background-color:"+ACCENT+"18;-fx-text-fill:"+ACCENT+";-fx-border-color:"+ACCENT+"55;-fx-border-radius:10;-fx-background-radius:10;-fx-border-width:1.5;-fx-font-size:12px;-fx-font-weight:bold;-fx-padding:0 14;-fx-cursor:hand;"));
        backToMarketBtn.setOnAction(e -> com.market.view.MarketSelectionView.show());

        topBar.getChildren().addAll(title, sp2, backToMarketBtn);

        // ── الصف الثاني: شريط البحث + أيقونة السلة (متوازيان) ──
        // أيقونة السلة
        Label cartCountLbl=new Label(String.valueOf(CART.size()));
        cartCountLbl.setStyle("-fx-background-color:#a78bfa;-fx-text-fill:white;-fx-font-size:12px;-fx-font-weight:bold;-fx-padding:1 5;-fx-background-radius:10;-fx-min-width:18;-fx-alignment:center;");
        cartCountLbl.setVisible(!CART.isEmpty());

        Label cartIcon=new Label("🛒");
        cartIcon.setStyle("-fx-font-size:24px;-fx-text-fill:#a78bfa;");

        Label cartTxt=new Label("السلة"); cartTxt.setStyle("-fx-font-size:12px;-fx-text-fill:#a78bfa;-fx-font-weight:bold;");

        StackPane cartBadge=new StackPane(cartIcon,cartCountLbl); StackPane.setAlignment(cartCountLbl,Pos.TOP_RIGHT);

        VBox cartBtn=new VBox(2, cartBadge, cartTxt); cartBtn.setAlignment(Pos.CENTER);
        cartBtn.setStyle("-fx-cursor:hand;-fx-background-color:#a78bfa22;-fx-background-radius:12;"
                       + "-fx-padding:6 12;-fx-border-color:#a78bfa88;-fx-border-radius:12;-fx-border-width:1.5;");
        cartBtn.setOnMouseEntered(e->cartBtn.setStyle("-fx-cursor:hand;-fx-background-color:#a78bfa44;-fx-background-radius:12;-fx-padding:6 12;-fx-border-color:#a78bfa;-fx-border-radius:12;-fx-border-width:2;"));
        cartBtn.setOnMouseExited(e-> cartBtn.setStyle("-fx-cursor:hand;-fx-background-color:#a78bfa22;-fx-background-radius:12;-fx-padding:6 12;-fx-border-color:#a78bfa88;-fx-border-radius:12;-fx-border-width:1.5;"));

        // حقل البحث
        TextField searchFld=new TextField(); searchFld.setPromptText("🔍 ابحث بالمنتج أو التاجر..."); searchFld.setPrefHeight(42); searchFld.setStyle(ThemeManager.fieldStyle());
        if (savedSearch != null) searchFld.setText(savedSearch.getText());
        HBox.setHgrow(searchFld, Priority.ALWAYS);

        // صف البحث والسلة معاً
        HBox searchBar=new HBox(12, searchFld, cartBtn);
        searchBar.setPadding(new Insets(8,20,8,20));
        searchBar.setAlignment(javafx.geometry.Pos.CENTER_RIGHT);
        searchBar.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
        searchBar.setStyle("-fx-background-color:"+ThemeManager.BG2()+";");

        // ── أيقونات الفلترة تحت العنوان على الجهة اليمنى ──
        ToggleGroup tg=new ToggleGroup();
        ToggleButton allBtn=filterBtn("الكل",tg), vegBtn=filterBtn("خضروات",tg), fruBtn=filterBtn("فواكه",tg);
        allBtn.setSelected(true);
        if (savedSel != null) { if(savedSel.equals("خضروات")) vegBtn.setSelected(true); else if(savedSel.equals("فواكه")) fruBtn.setSelected(true); }
        HBox filters=new HBox(6,allBtn,vegBtn,fruBtn); filters.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
        HBox filtersBar=new HBox();filtersBar.setPadding(new Insets(4,20,8,20));filtersBar.setStyle("-fx-background-color:"+ThemeManager.BG2()+";-fx-border-color:"+ThemeManager.BORDER()+";-fx-border-width:0 0 1 0;");
        filtersBar.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
        filtersBar.getChildren().add(filters);

        // شبكة المنتجات
        FlowPane grid=new FlowPane(16,16); grid.setPadding(new Insets(18)); grid.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
        ScrollPane gridScroll=new ScrollPane(grid); gridScroll.setFitToWidth(true); gridScroll.setMaxSize(Double.MAX_VALUE,Double.MAX_VALUE);
        gridScroll.setStyle("-fx-background-color:transparent;-fx-background:"+ThemeManager.BG()+";"); VBox.setVgrow(gridScroll,Priority.ALWAYS);

        Runnable refresh=()->{
            grid.getChildren().clear();
            String kw=searchFld.getText().trim().toLowerCase();
            String sel=((ToggleButton)tg.getSelectedToggle()).getText();
            // ── فلترة بالسوق الحالي أولاً ──
            String currentMktId = SharedData.currentMarket != null ? SharedData.currentMarket.id : "";
            SharedData.products.stream().filter(p->!p.deleted && p.availableQuantity()>0)
                .filter(p -> currentMktId.isEmpty() || currentMktId.equals(p.marketId))
                .filter(p->sel.equals("الكل")||p.type.equals(sel))
                .filter(p->kw.isEmpty()||p.name.toLowerCase().contains(kw)||p.wholesalerName.toLowerCase().contains(kw))
                .forEach(p->grid.getChildren().add(productCard(p, cartCountLbl, mainLayout, leftSide, topBar, grid, tg, searchFld)));
        };
        refresh.run();
        searchFld.textProperty().addListener((o,v,n)->refresh.run());
        tg.selectedToggleProperty().addListener((o,v,n)->refresh.run());

        leftSide.getChildren().addAll(topBar, searchBar, filtersBar, gridScroll);

        // ── بناء السلة ──
        VBox cartPanel = buildCartPanel(cartCountLbl, mainLayout, leftSide, topBar, grid, tg, searchFld);

        // السلة تظهر فقط إذا كان المستخدم فتحها يدوياً مسبقاً
        mainLayout.getChildren().add(leftSide);
        if (cartOpen) {
            mainLayout.getChildren().add(cartPanel);
        }

        // عند ضغط السلة: toggle — مع تحديث فوري عند الفتح
        cartBtn.setOnMouseClicked(e -> {
            if (cartOpen) {
                cartOpen = false;
                mainLayout.getChildren().remove(cartPanel);
            } else {
                cartOpen = true;
                if (!mainLayout.getChildren().contains(cartPanel))
                    mainLayout.getChildren().add(cartPanel);
                // تحديث محتوى السلة فوراً عند الفتح (إصلاح مشكلة المنتجات لا تظهر أول مرة)
                if (cartRefresher != null) cartRefresher.run();
            }
        });

        ScrollPane sp3=new ScrollPane(mainLayout); sp3.setFitToWidth(true); sp3.setFitToHeight(true);
        sp3.setMaxSize(Double.MAX_VALUE,Double.MAX_VALUE); sp3.setStyle("-fx-background-color:transparent;-fx-background:transparent;");

        // ── مستمع تحديث الطلبات (تحديث الكميات المتاحة فوراً) ──
        Runnable orderListenerRetailer = () -> javafx.application.Platform.runLater(refresh);
        SharedData.addOrderUpdateListener(orderListenerRetailer);

        // ✅ FIX: مستمع تحديث المنتجات من Supabase (تاجر الجملة أضاف منتجاً من حاسوب آخر)
        Runnable productsListenerRetailer = () -> javafx.application.Platform.runLater(refresh);
        com.market.sync.SyncService.getInstance().addProductsChangeListener(productsListenerRetailer);

        sp3.sceneProperty().addListener((obs, oldScene, newScene) -> {
            if (newScene == null) {
                SharedData.removeOrderUpdateListener(orderListenerRetailer);
                com.market.sync.SyncService.getInstance().removeProductsChangeListener(productsListenerRetailer);
            }
        });

        return sp3;
    }

    // ── بناء لوحة السلة ──────────────────────────────────
    private static VBox buildCartPanel(Label cartCountLbl, HBox mainLayout, VBox leftSide,
                                        HBox topBar, FlowPane grid, ToggleGroup tg, TextField searchFld) {
        VBox panel = new VBox(0);
        panel.setPrefWidth(340); panel.setMinWidth(340); panel.setMaxWidth(340);
        panel.setStyle("-fx-background-color:"+ThemeManager.BG2()+";-fx-border-color:"+ThemeManager.BORDER()+";-fx-border-width:0 0 0 1;");
        panel.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);

        // رأس السلة
        HBox header = new HBox(10); header.setPadding(new Insets(14,16,14,16)); header.setAlignment(Pos.CENTER_LEFT);
        header.setStyle("-fx-border-color:"+ThemeManager.BORDER()+";-fx-border-width:0 0 1 0;");
        header.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
        Label cartTitle=new Label("🛒 سلة الطلب"); cartTitle.setStyle("-fx-font-size:15px;-fx-font-weight:bold;-fx-text-fill:"+ThemeManager.TEXT1()+";");
        Region hsp=new Region(); HBox.setHgrow(hsp, Priority.ALWAYS);
        Button clearAllBtn=new Button("🗑 حذف الكل");
        clearAllBtn.setStyle("-fx-background-color:#ff6b6b22;-fx-text-fill:#ff6b6b;-fx-font-size:12px;-fx-background-radius:6;-fx-padding:4 8;-fx-cursor:hand;");
        clearAllBtn.setVisible(!CART.isEmpty());
        header.getChildren().addAll(cartTitle, hsp, clearAllBtn);

        // محتوى السلة
        VBox cartBody = new VBox(0); VBox.setVgrow(cartBody, Priority.ALWAYS);

        // دالة لتحديث عرض السلة
        Runnable[] refreshCart = new Runnable[1];

        // ربط المراجع المشتركة لتحديث السلة من خارج الـ panel
        cartCountLblRef = cartCountLbl;

        Button confirmBtn=new Button("📤 تأكيد الطلب وعرض الفاتورة");
        confirmBtn.setPrefWidth(Double.MAX_VALUE); confirmBtn.setPrefHeight(46);
        confirmBtn.setStyle("-fx-background-color:"+ACCENT+";-fx-text-fill:#0f1117;-fx-font-size:13px;-fx-font-weight:bold;-fx-background-radius:0 0 0 0;-fx-cursor:hand;");

        refreshCart[0] = () -> {
            cartBody.getChildren().clear();
            if (CART.isEmpty()) {
                // حالة السلة فارغة
                VBox empty = new VBox(14); empty.setAlignment(Pos.CENTER); empty.setPadding(new Insets(40,20,40,20));
                Label emptyIcon = new Label("🛒"); emptyIcon.setStyle("-fx-font-size:48px;-fx-opacity:0.3;");
                Label emptyTxt = new Label("السلة فارغة"); emptyTxt.setStyle("-fx-text-fill:"+ThemeManager.TEXT2()+";-fx-font-size:16px;-fx-font-weight:bold;");
                Label sadFace = new Label("😕"); sadFace.setStyle("-fx-font-size:32px;");
                Button shopBtn = new Button("🛍 اذهب للتسوق");
                shopBtn.setPrefWidth(200); shopBtn.setPrefHeight(40);
                shopBtn.setStyle("-fx-background-color:"+ACCENT+";-fx-text-fill:#0f1117;-fx-font-size:12px;-fx-font-weight:bold;-fx-background-radius:10;-fx-cursor:hand;");
                shopBtn.setOnAction(e -> { cartOpen = false; mainLayout.getChildren().remove(panel); });
                empty.getChildren().addAll(sadFace, emptyIcon, emptyTxt, shopBtn);
                cartBody.getChildren().add(empty);
                clearAllBtn.setVisible(false);
                confirmBtn.setVisible(false);
            } else {
                clearAllBtn.setVisible(true);
                confirmBtn.setVisible(true);
                VBox itemsScroll = new VBox(8);
                itemsScroll.setPadding(new Insets(10, 10, 10, 10));
                double grand = 0;
                Map<String,List<CartEntry>> byW = new LinkedHashMap<>();
                for (CartEntry ce : CART) byW.computeIfAbsent(ce.product.wholesalerName, k->new ArrayList<>()).add(ce);

                for (Map.Entry<String,List<CartEntry>> entry : byW.entrySet()) {
                    Label wLbl = new Label("🏪 "+entry.getKey()); wLbl.setStyle("-fx-font-size:12px;-fx-font-weight:bold;-fx-text-fill:"+ACCENT+";-fx-padding:8 14 4 14;");
                    itemsScroll.getChildren().add(wLbl);
                    for (CartEntry ce : entry.getValue()) {
                        VBox itemCard = new VBox(7); itemCard.setPadding(new Insets(12,14,12,14));
                        itemCard.setStyle(
                            "-fx-background-color:" + ThemeManager.BG3() + ";" +
                            "-fx-background-radius:12;" +
                            "-fx-border-color:" + ThemeManager.BORDER() + ";" +
                            "-fx-border-radius:12;-fx-border-width:1;" +
                            "-fx-effect:dropshadow(gaussian,#00000012,4,0,0,1);"
                        );

                        // صف الاسم + الإجمالي + زر الحذف
                        HBox nameRow=new HBox(8); nameRow.setAlignment(Pos.CENTER_RIGHT);
                        Label pn=new Label(ce.product.name);
                        pn.setStyle("-fx-text-fill:" + ThemeManager.TEXT1() + ";-fx-font-size:14px;-fx-font-weight:bold;");
                        Region isp=new Region(); HBox.setHgrow(isp, Priority.ALWAYS);
                        Label pr=new Label(String.format("%.2f دج", ce.product.retailPrice() * ce.qty));
                        pr.setStyle("-fx-text-fill:" + ACCENT + ";-fx-font-size:14px;-fx-font-weight:bold;");
                        Button del=new Button("✕");
                        del.setStyle("-fx-background-color:#ff6b6b22;-fx-text-fill:#ff6b6b;-fx-background-radius:6;-fx-padding:3 7;-fx-cursor:hand;-fx-font-weight:bold;");
                        del.setOnAction(e2->{CART.remove(ce);cartCountLbl.setText(String.valueOf(CART.size()));cartCountLbl.setVisible(!CART.isEmpty());refreshCart[0].run();});
                        nameRow.getChildren().addAll(pn, isp, pr, del);

                        // صف طريقة الحساب: X كغ × Y دج/كغ × Z صندوق
                        String bType = ce.product.boxType != null ? ce.product.boxType : "صندوق";
                        Label formulaLbl = new Label(String.format(
                            "%d كغ  ×  %.2f دج/كغ  =  %.2f دج/صندوق",
                            ce.product.kgPerBox,
                            ce.product.pricePerKgTotal(),
                            ce.product.retailPrice()
                        ));
                        formulaLbl.setStyle("-fx-text-fill:" + ThemeManager.TEXT2() + ";-fx-font-size:11px;");

                        // +/- الكمية مع عرض "X صندوق"
                        Button minus=qBtn("−");
                        Label qty=new Label(ce.qty + "  " + bType);
                        qty.setStyle("-fx-font-size:12px;-fx-font-weight:bold;-fx-min-width:80;-fx-alignment:CENTER;-fx-text-fill:" + ThemeManager.TEXT1() + ";");
                        Button plus=qBtn("+");
                        plus.setStyle(plus.getStyle().replace(ThemeManager.BG3(), ACCENT).replace(ThemeManager.TEXT1(), "#0f1117"));
                        minus.setOnAction(e2->{if(ce.qty>1)ce.qty--;else CART.remove(ce);cartCountLbl.setText(String.valueOf(CART.size()));cartCountLbl.setVisible(!CART.isEmpty());refreshCart[0].run();});
                        plus.setOnAction(e2->{if(ce.qty<ce.product.availableQuantity()){ce.qty++;refreshCart[0].run();}else{Alert w=new Alert(Alert.AlertType.WARNING);w.setHeaderText("⚠ المتاح: "+ce.product.availableQuantity()+" صندوق فقط");w.showAndWait();}});
                        HBox qtyRow=new HBox(8, plus, qty, minus);
                        qtyRow.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
                        qtyRow.setAlignment(Pos.CENTER_RIGHT);

                        itemCard.getChildren().addAll(nameRow, formulaLbl, qtyRow);
                        itemsScroll.getChildren().add(itemCard);
                        grand+=ce.product.retailPrice()*ce.qty;
                    }
                }
                // إجمالي
                HBox totalRow=new HBox(); totalRow.setPadding(new Insets(12,14,12,14)); totalRow.setAlignment(Pos.CENTER_RIGHT);
                totalRow.setStyle("-fx-border-color:"+ThemeManager.BORDER()+";-fx-border-width:0 0 1 0;");
                Label tl=new Label("الإجمالي:"); tl.setStyle("-fx-font-size:14px;-fx-font-weight:bold;-fx-text-fill:"+ThemeManager.TEXT1()+";");
                Region tsp=new Region(); HBox.setHgrow(tsp, Priority.ALWAYS);
                Label tv=new Label(String.format("%.2f دج",grand)); tv.setStyle("-fx-font-size:16px;-fx-font-weight:bold;-fx-text-fill:"+ACCENT+";");
                totalRow.getChildren().addAll(tl,tsp,tv);
                itemsScroll.getChildren().add(totalRow);

                ScrollPane scrollItems=new ScrollPane(itemsScroll); scrollItems.setFitToWidth(true); VBox.setVgrow(scrollItems, Priority.ALWAYS);
                scrollItems.setStyle("-fx-background-color:transparent;-fx-background:transparent;");
                cartBody.getChildren().add(scrollItems);
            }
        };
        refreshCart[0].run();
        // تحديث المرجع المشترك بعد تعريف الـ lambda
        cartRefresher = refreshCart[0];

        clearAllBtn.setOnAction(e->{
            Alert confirm=new Alert(Alert.AlertType.CONFIRMATION);confirm.setTitle("تأكيد");confirm.setHeaderText("🗑 حذف جميع المنتجات من السلة؟");
            confirm.showAndWait().ifPresent(res->{if(res==ButtonType.OK){CART.clear();cartCountLbl.setText("0");cartCountLbl.setVisible(false);refreshCart[0].run();}});
        });

        confirmBtn.setOnAction(e->{
            if(CART.isEmpty())return;
            String uid=Session.get().username,uName=Session.getName();

            // ── التحقق من توفر الكمية المتاحة (availableQuantity) لكل منتج ──
            List<String> stockErrors=new ArrayList<>();
            for(CartEntry ce:CART){
                int avail=ce.product.availableQuantity();
                if(ce.qty>avail)
                    stockErrors.add("❌ "+ce.product.name+": طلبت "+ce.qty+" صندوق — المتاح فعلاً: "+avail+" صندوق");
            }
            if(!stockErrors.isEmpty()){
                Alert err=new Alert(Alert.AlertType.ERROR);
                err.setTitle("مخزون غير كافٍ");
                err.setHeaderText("⚠ بعض المنتجات لا تتوفر بالكمية المطلوبة:");
                err.setContentText(String.join("\n",stockErrors));
                err.showAndWait();
                return;
            }

            Map<String,List<CartEntry>> byW=new LinkedHashMap<>();for(CartEntry ce:CART)byW.computeIfAbsent(ce.product.wholesalerId,k->new ArrayList<>()).add(ce);
            List<Invoice> created=new ArrayList<>();
            List<Order> pendingOrders=new ArrayList<>();
            for(Map.Entry<String,List<CartEntry>> entry:byW.entrySet()){
                String wid=entry.getKey(),wname=entry.getValue().get(0).product.wholesalerName;
                Order order=new Order(SharedData.genId("ORD-"),uid,uName,wid,wname);
                for(CartEntry ce:entry.getValue()){
                    order.items.add(new Order.OrderItem(ce.product.id,ce.product.name,ce.product.type,ce.product.retailPrice(),ce.qty,ce.product.profitMargin,ce.product.kgPerBox));
                    // ✅ حجز الكمية: تحديث الذاكرة + SQLite + Supabase
                    ce.product.reservedQuantity=Math.min(ce.product.quantity, ce.product.reservedQuantity+ce.qty);
                    // ✅ حفظ في SQLite فوراً (يمنع ضياع التغيير عند إعادة التحميل)
                    com.market.sync.SyncService.getInstance().products()
                        .updateStock(ce.product.id, ce.product.quantity, ce.product.reservedQuantity);
                    // ✅ رفع إلى Supabase
                    SupabaseSync.updateProductStock(ce.product);
                }
                order.calcTotal();
                order.status="قيد الانتظار"; // معلقة حتى يقبل تاجر الجملة
                SharedData.orders.add(order);
                SupabaseSync.saveOrder(order); // ✅ حفظ الطلب في SQLite وجدولته للمزامنة مع Supabase
                pendingOrders.add(order);
                // إشعار لتاجر التجزئة بأن طلبه في الانتظار
                NotificationManager.addForUser(uName,"🕐 طلبك قيد المراجعة","طلبك من "+wname+" بمبلغ "+String.format("%.2f دج",order.totalAmount)+" ينتظر موافقة التاجر","info");
                // إشعار لتاجر الجملة بطلب جديد — مشروط بإعداداته
                SharedData.notifyUser(wid,SharedData.NOTIF_NEW_ORDER,"📦 طلب جديد!","طلب من "+uName+" بمبلغ "+String.format("%.2f دج",order.totalAmount)+" ينتظر موافقتك","warning");
            }
            List<CartEntry> snap=new ArrayList<>(CART);CART.clear();cartCountLbl.setText("0");cartCountLbl.setVisible(false);
            cartOpen=false;
            // ✅ إشعار الجدول بتحديث المخزون المحجوز فوراً (تاجر الجملة يرى التغيير)
            SharedData.notifyOrderUpdated();
            SharedData.notifyDataUpdated();
            // ✅ مزامنة فورية للمنتجات والطلبات مع Supabase
            com.market.sync.SyncService.getInstance().triggerOrdersSync();
            com.market.sync.SyncService.getInstance().triggerProductsSync();
            RetailerView.content.getChildren().setAll(orderInvoicePage(snap,created));
        });

        VBox.setVgrow(cartBody, Priority.ALWAYS);
        panel.getChildren().addAll(header, cartBody, confirmBtn);
        return panel;
    }

    private static VBox productCard(Product p, Label cartCountLbl, HBox mainLayout, VBox leftSide,
                                     HBox topBar, FlowPane grid, ToggleGroup tg, TextField searchFld) {
        VBox card=new VBox(10); card.setAlignment(Pos.CENTER); card.setPrefWidth(185); card.setPrefHeight(245); card.setPadding(new Insets(16,12,16,12));
        String base="-fx-background-color:"+ThemeManager.BG2()+";-fx-background-radius:14;-fx-border-color:"+ThemeManager.BORDER()+";-fx-border-radius:14;-fx-border-width:1;-fx-cursor:hand;";
        String hover="-fx-background-color:"+ThemeManager.BG3()+";-fx-background-radius:14;-fx-border-color:"+ACCENT+";-fx-border-radius:14;-fx-border-width:1;-fx-cursor:hand;";
        card.setStyle(base);
        String[] colors={"#4d9fff","#00e5a0","#fb923c","#a78bfa","#ff6b6b"};int ci=Math.abs(p.name.hashCode())%colors.length;
        StackPane iconBox=new StackPane();Circle c=new Circle(28);c.setFill(Color.web(colors[ci]+"33"));c.setStroke(Color.web(colors[ci]+"66"));c.setStrokeWidth(1);Label fl=new Label(p.type.equals("خضروات")?"🥬":"🍊");fl.setStyle("-fx-font-size:20px;");iconBox.getChildren().addAll(c,fl);
        Label nm=new Label(p.name);nm.setStyle("-fx-font-size:13px;-fx-font-weight:bold;-fx-text-fill:"+ThemeManager.TEXT1()+";");nm.setAlignment(Pos.CENTER);
        Label traderLbl=new Label("🏪 "+p.wholesalerName);traderLbl.setStyle("-fx-font-size:12px;-fx-text-fill:"+ThemeManager.TEXT2()+";-fx-background-color:"+ThemeManager.BG3()+";-fx-padding:2 6;-fx-background-radius:8;");
        // عرض سعر الكيلو + السعر الخاص
        Label priceKgLbl=new Label(String.format("%.2f دج/كغ", p.pricePerKgTotal()));
        priceKgLbl.setStyle("-fx-font-size:12px;-fx-font-weight:bold;-fx-text-fill:"+ACCENT+";");
        // عرض عدد الصناديق + نوع الصندوق
        String boxInfo = p.availableQuantity() + " " + (p.boxType != null ? p.boxType : "صندوق");
        Label qtyLbl=new Label("📦 " + boxInfo);
        qtyLbl.setStyle("-fx-font-size:12px;-fx-text-fill:#00e5a0;");
        card.getChildren().addAll(iconBox,nm,traderLbl,priceKgLbl,qtyLbl);
        card.setOnMouseEntered(e->card.setStyle(hover));card.setOnMouseExited(e->card.setStyle(base));
        card.setOnMouseClicked(e -> showAddToCartDialog(p, cartCountLbl));
        return card;
    }

    // ══════════════════════════════════════════════════════════
    //  نافذة "إضافة للسلة" — تصميم حديث بالبطاقات
    // ══════════════════════════════════════════════════════════
    private static void showAddToCartDialog(Product p, Label cartCountLbl) {
        javafx.stage.Stage dlg = new javafx.stage.Stage();
        dlg.initModality(javafx.stage.Modality.APPLICATION_MODAL);
        dlg.setTitle("🛍 إضافة للسلة");
        dlg.setResizable(false);

        String bType       = p.boxType != null ? p.boxType : "صندوق";
        double pricePerKg  = p.pricePerKgTotal();
        double boxPrice    = p.retailPrice();          // kgPerBox × pricePerKg
        int    available   = p.availableQuantity();

        VBox root = new VBox(14);
        root.setPadding(new Insets(22, 20, 18, 20));
        root.setStyle("-fx-background-color:" + ThemeManager.BG() + ";");
        root.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
        root.setPrefWidth(360);

        // ── عنوان النافذة ────────────────────────────────────
        Label title = new Label("🛍 إضافة للسلة");
        title.setStyle("-fx-font-size:17px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";");

        // ── دالة مساعدة لبناء بطاقة ──────────────────────────
        // card(children...) → VBox ببطاقة مريحة
        java.util.function.Supplier<VBox> newCard = () -> {
            VBox c = new VBox(8);
            c.setPadding(new Insets(14, 16, 14, 16));
            c.setStyle(
                "-fx-background-color:" + ThemeManager.BG2() + ";" +
                "-fx-background-radius:14;" +
                "-fx-border-color:" + ThemeManager.BORDER() + ";" +
                "-fx-border-radius:14;" +
                "-fx-border-width:1;" +
                "-fx-effect:dropshadow(gaussian,#00000018,6,0,0,2);"
            );
            return c;
        };

        // ═══ البطاقة 1: التاجر + المنتج + سعر الكيلو ════════
        VBox card1 = newCard.get();
        String[] palColors = {"#4d9fff","#00e5a0","#fb923c","#a78bfa","#ff6b6b"};
        String pColor = palColors[Math.abs(p.name.hashCode()) % palColors.length];

        Label traderLbl = new Label("🏪  " + p.wholesalerName);
        traderLbl.setStyle("-fx-font-size:11px;-fx-text-fill:" + ThemeManager.TEXT2() +
            ";-fx-background-color:" + ThemeManager.BG3() +
            ";-fx-padding:3 8;-fx-background-radius:20;");
        String wPhoneDlg = UserAccount.DB.stream().filter(u -> u.username.equals(p.wholesalerId)).findFirst().map(u -> u.phone != null ? u.phone : "").orElse("");
        String phoneText = !wPhoneDlg.isEmpty() ? "📞 " + wPhoneDlg : "";
        Label phoneDlgLbl = new Label(phoneText);
        phoneDlgLbl.setStyle("-fx-font-size:11px;-fx-text-fill:" + ThemeManager.TEXT2() + ";-fx-padding:3 4;");
        phoneDlgLbl.setVisible(!phoneText.isEmpty());
        phoneDlgLbl.setManaged(!phoneText.isEmpty());
        HBox traderRow1 = new HBox(8);
        traderRow1.setAlignment(javafx.geometry.Pos.CENTER_RIGHT);
        traderRow1.setMaxWidth(Double.MAX_VALUE);
        if (!phoneText.isEmpty()) {
            traderRow1.getChildren().addAll(traderLbl, phoneDlgLbl);
        } else {
            traderRow1.getChildren().add(traderLbl);
        }

        Label productName = new Label(p.name);
        productName.setStyle("-fx-font-size:18px;-fx-font-weight:bold;-fx-text-fill:" + pColor + ";");

        Label priceKgLbl = new Label(String.format("💰  %.2f دج / كغ", pricePerKg));
        priceKgLbl.setStyle("-fx-font-size:13px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";");

        card1.getChildren().addAll(traderRow1, productName, priceKgLbl);

        // ═══ البطاقة 2: نوع الصندوق + وزنه ══════════════════
        VBox card2 = newCard.get();
        Label boxTypeTitle = new Label("📦  نوع التغليف");
        boxTypeTitle.setStyle("-fx-font-size:11px;-fx-text-fill:" + ThemeManager.TEXT2() + ";");

        Label boxDetail = new Label(bType + "  —  " + p.kgPerBox + " كغ/صندوق");
        boxDetail.setStyle("-fx-font-size:15px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";");

        card2.getChildren().addAll(boxTypeTitle, boxDetail);

        // ═══ البطاقة 3: حساب سعر الصندوق ════════════════════
        VBox card3 = newCard.get();
        Label calcTitle = new Label("🧮  سعر الصندوق الواحد");
        calcTitle.setStyle("-fx-font-size:11px;-fx-text-fill:" + ThemeManager.TEXT2() + ";");

        Label calcFormula = new Label(String.format("%d كغ  ×  %.2f دج/كغ", p.kgPerBox, pricePerKg));
        calcFormula.setStyle("-fx-font-size:12px;-fx-text-fill:" + ThemeManager.TEXT2() + ";");

        Label calcResult = new Label(String.format("=  %.2f دج", boxPrice));
        calcResult.setStyle("-fx-font-size:20px;-fx-font-weight:bold;-fx-text-fill:" + ACCENT + ";");

        javafx.scene.shape.Line sep3 = new javafx.scene.shape.Line(0, 0, 290, 0);
        sep3.setStroke(Color.web(ThemeManager.BORDER()));

        card3.getChildren().addAll(calcTitle, calcFormula, sep3, calcResult);

        // ═══ البطاقة 4: عدد الصناديق + إجمالي ═══════════════
        VBox card4 = newCard.get();
        Label qtyTitle = new Label("📋  عدد الصناديق المطلوبة");
        qtyTitle.setStyle("-fx-font-size:11px;-fx-text-fill:" + ThemeManager.TEXT2() + ";");

        Label availLbl = new Label("المتوفر حالياً:  " + available + "  " + bType);
        availLbl.setStyle("-fx-font-size:12px;-fx-text-fill:#00e5a0;-fx-font-weight:bold;");

        // حقل الإدخال مع أزرار +/-
        Button minusBtn = new Button("−");
        minusBtn.setStyle("-fx-background-color:" + ThemeManager.BG3() +
            ";-fx-text-fill:" + ThemeManager.TEXT1() +
            ";-fx-font-size:18px;-fx-font-weight:bold;-fx-background-radius:10;" +
            "-fx-min-width:40;-fx-min-height:40;-fx-cursor:hand;");

        TextField qtyField = new TextField("1");
        qtyField.setStyle("-fx-font-size:18px;-fx-font-weight:bold;-fx-alignment:CENTER;" +
            "-fx-background-color:" + ThemeManager.BG3() +
            ";-fx-text-fill:" + ThemeManager.TEXT1() +
            ";-fx-background-radius:10;-fx-border-color:" + ThemeManager.BORDER() +
            ";-fx-border-radius:10;-fx-border-width:1;");
        qtyField.setPrefWidth(72);
        qtyField.setPrefHeight(42);

        Button plusBtn = new Button("+");
        plusBtn.setStyle("-fx-background-color:" + ACCENT +
            ";-fx-text-fill:#0f1117;-fx-font-size:18px;-fx-font-weight:bold;" +
            "-fx-background-radius:10;-fx-min-width:40;-fx-min-height:40;-fx-cursor:hand;");

        HBox qtyRow = new HBox(10, plusBtn, qtyField, minusBtn);
        qtyRow.setAlignment(Pos.CENTER_RIGHT);

        // إجمالي السعر يتحدث تلقائياً
        Label totalPriceLbl = new Label(String.format("الإجمالي:  %.2f دج", boxPrice));
        totalPriceLbl.setStyle("-fx-font-size:15px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";");

        // تحذير الكمية الزائدة
        Label warnLbl = new Label("⚠  الكمية المطلوبة تتجاوز المتوفر!");
        warnLbl.setStyle("-fx-font-size:12px;-fx-text-fill:#ff6b6b;-fx-font-weight:bold;");
        warnLbl.setVisible(false);
        warnLbl.setManaged(false);

        // دالة تحديث الإجمالي والتحذير
        Runnable updateTotal = () -> {
            try {
                int q = Integer.parseInt(qtyField.getText().trim());
                if (q < 1) q = 1;
                double tot = boxPrice * q;
                totalPriceLbl.setText(String.format("الإجمالي:  %.2f دج", tot));
                boolean over = q > available;
                warnLbl.setVisible(over);
                warnLbl.setManaged(over);
                qtyField.setStyle(qtyField.getStyle().replace(
                    over ? ThemeManager.BORDER() : "#ff6b6b66",
                    over ? "#ff6b6b66" : ThemeManager.BORDER()));
            } catch (NumberFormatException ignored) {}
        };
        qtyField.textProperty().addListener((obs, o, n) -> updateTotal.run());

        plusBtn.setOnAction(ev -> {
            try {
                int q = Integer.parseInt(qtyField.getText().trim());
                if (q < available) qtyField.setText(String.valueOf(q + 1));
            } catch (Exception ignored) {}
        });
        minusBtn.setOnAction(ev -> {
            try {
                int q = Integer.parseInt(qtyField.getText().trim());
                if (q > 1) qtyField.setText(String.valueOf(q - 1));
            } catch (Exception ignored) {}
        });

        card4.getChildren().addAll(qtyTitle, availLbl, qtyRow, warnLbl, totalPriceLbl);

        // ── أزرار OK / Cancel ────────────────────────────────
        Button okBtn = new Button("✅  إضافة للسلة");
        okBtn.setPrefHeight(46);
        okBtn.setPrefWidth(210);
        okBtn.setMaxWidth(Double.MAX_VALUE);
        okBtn.setStyle("-fx-background-color:" + ACCENT +
            ";-fx-text-fill:#0f1117;-fx-font-size:14px;-fx-font-weight:bold;" +
            "-fx-background-radius:12;-fx-cursor:hand;");

        Button cancelBtn = new Button("إلغاء");
        cancelBtn.setPrefHeight(46);
        cancelBtn.setPrefWidth(120);
        cancelBtn.setMaxWidth(Double.MAX_VALUE);
        cancelBtn.setStyle("-fx-background-color:#ff6b6b22;-fx-text-fill:#ff6b6b;" +
            "-fx-font-size:13px;-fx-font-weight:bold;-fx-background-radius:12;" +
            "-fx-border-color:#ff6b6b55;-fx-border-radius:12;-fx-border-width:1;-fx-cursor:hand;");
        cancelBtn.setOnAction(ev -> dlg.close());

        okBtn.setOnAction(ev -> {
            try {
                int qty = Integer.parseInt(qtyField.getText().trim());
                if (qty <= 0) return;
                if (qty > available) {
                    warnLbl.setVisible(true); warnLbl.setManaged(true); return;
                }
                CART.stream().filter(ce -> ce.product.id.equals(p.id)).findFirst()
                    .ifPresentOrElse(ce -> {
                        if (ce.qty + qty > available) {
                            warnLbl.setVisible(true); warnLbl.setManaged(true);
                        } else {
                            ce.qty += qty;
                            dlg.close();
                        }
                    }, () -> {
                        CART.add(new CartEntry(p, qty));
                        dlg.close();
                    });
                cartCountLbl.setText(String.valueOf(CART.size()));
                cartCountLbl.setVisible(!CART.isEmpty());
                if (cartOpen && cartRefresher != null) cartRefresher.run();
            } catch (Exception ignored) {}
        });

        HBox btnRow = new HBox(10, okBtn, cancelBtn);
        btnRow.setPadding(new Insets(4, 20, 16, 20));
        btnRow.setAlignment(Pos.CENTER_RIGHT);
        HBox.setHgrow(okBtn, Priority.ALWAYS);

        root.getChildren().addAll(title, card1, card2, card3, card4);

        // المحتوى داخل ScrollPane قابل للتمرير، والأزرار ثابتة دائماً في الأسفل
        ScrollPane sp = new ScrollPane(root);
        sp.setFitToWidth(true);
        sp.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        sp.setStyle("-fx-background-color:transparent;-fx-background:" + ThemeManager.BG() + ";-fx-border-width:0;");
        VBox.setVgrow(sp, Priority.ALWAYS);

        VBox wrapper = new VBox(0, sp, btnRow);
        wrapper.setStyle("-fx-background-color:" + ThemeManager.BG() + ";");
        wrapper.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);

        dlg.setScene(new javafx.scene.Scene(wrapper, 390, 600));
        dlg.setMinHeight(520);
        dlg.show();
    }

    // ── فاتورة مقسّمة حسب تاجر الجملة ───────────────────────
    private static ScrollPane orderInvoicePage(List<CartEntry> items, List<Invoice> invoices) {
        VBox page=new VBox(20);page.setPadding(new Insets(32));page.setStyle("-fx-background-color:"+ThemeManager.BG()+";");page.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
        Label ok=new Label("🕐 تم إرسال طلبك للمراجعة!");ok.setStyle("-fx-font-size:20px;-fx-font-weight:bold;-fx-text-fill:#fb923c;");
        Label waitNote=new Label("⏳ ستصلك الفاتورة الرسمية بعد موافقة تاجر الجملة على كل طلب");
        waitNote.setStyle("-fx-text-fill:#fb923c;-fx-font-size:12px;-fx-background-color:#fb923c18;-fx-padding:10 16;-fx-background-radius:8;");
        waitNote.setWrapText(true);

        // تقسيم المنتجات حسب تاجر الجملة
        Map<String,List<CartEntry>> byW=new LinkedHashMap<>();
        for(CartEntry ce:items) byW.computeIfAbsent(ce.product.wholesalerName,k->new ArrayList<>()).add(ce);

        // عنوان قسم الفواتير المؤقتة
        Label invoicesTitle=new Label("🧾 الفواتير المؤقتة");
        invoicesTitle.setStyle("-fx-font-size:16px;-fx-font-weight:bold;-fx-text-fill:"+ThemeManager.TEXT1()+";");

        double grandTotal=0;
        int invoiceNum=1;
        // حساب الإجمالي الكلي مسبقاً
        for(Map.Entry<String,List<CartEntry>> entry:byW.entrySet()){
            grandTotal+=entry.getValue().stream().mapToDouble(ce->ce.product.retailPrice()*ce.qty).sum();
        }

        for(Map.Entry<String,List<CartEntry>> entry:byW.entrySet()){
            double wTotal=entry.getValue().stream().mapToDouble(ce->ce.product.retailPrice()*ce.qty).sum();
            final int num=invoiceNum;
            final String wholesalerName=entry.getKey();
            final List<CartEntry> cartEntries=entry.getValue();
            final double invoiceTotal=wTotal;

            // بطاقة الفاتورة المطوية
            VBox invCard=new VBox(0);invCard.setPadding(new Insets(0));
            invCard.setStyle(ThemeManager.cardStyle()+"-fx-border-color:"+ACCENT+"44;-fx-border-width:1;-fx-background-radius:14;-fx-effect:dropshadow(gaussian,#00000018,6,0,0,2);");

            // رأس الفاتورة (قابل للنقر)
            HBox invHeader=new HBox(12);invHeader.setAlignment(Pos.CENTER_RIGHT);invHeader.setPadding(new Insets(16,18,16,18));
            invHeader.setStyle("-fx-cursor:hand;-fx-background-radius:14;");

            // أيقونة الفاتورة
            Label invIcon=new Label("🧾");invIcon.setStyle("-fx-font-size:20px;");
            // اسم الفاتورة
            VBox invInfo=new VBox(3);
            Label invTitle=new Label("فاتورة "+num);invTitle.setStyle("-fx-font-size:15px;-fx-font-weight:bold;-fx-text-fill:"+ThemeManager.TEXT1()+";");
            Label invSubtitle=new Label("من: "+wholesalerName);invSubtitle.setStyle("-fx-font-size:12px;-fx-text-fill:"+ThemeManager.TEXT2()+";");
            invInfo.getChildren().addAll(invTitle,invSubtitle);
            HBox.setHgrow(invInfo,Priority.ALWAYS);

            // إجمالي الفاتورة
            Label invTotalLbl=new Label(String.format("%.2f دج",invoiceTotal));
            invTotalLbl.setStyle("-fx-font-size:14px;-fx-font-weight:bold;-fx-text-fill:"+ACCENT+";");

            // شارة الحالة
            Label statusBadge=new Label("⏳ انتظار");
            statusBadge.setStyle("-fx-background-color:#fb923c22;-fx-text-fill:#fb923c;-fx-font-size:11px;-fx-font-weight:bold;-fx-padding:3 8;-fx-background-radius:8;");

            // زر تفاصيل الفاتورة
            Button detailsBtn=new Button("📄 تفاصيل الفاتورة");
            detailsBtn.setStyle("-fx-background-color:"+ACCENT+";-fx-text-fill:#0f1117;-fx-font-size:12px;-fx-font-weight:bold;-fx-background-radius:8;-fx-padding:7 14;-fx-cursor:hand;");
            detailsBtn.setOnMouseEntered(ev->detailsBtn.setStyle("-fx-background-color:"+ACCENT+"cc;-fx-text-fill:#0f1117;-fx-font-size:12px;-fx-font-weight:bold;-fx-background-radius:8;-fx-padding:7 14;-fx-cursor:hand;"));
            detailsBtn.setOnMouseExited(ev->detailsBtn.setStyle("-fx-background-color:"+ACCENT+";-fx-text-fill:#0f1117;-fx-font-size:12px;-fx-font-weight:bold;-fx-background-radius:8;-fx-padding:7 14;-fx-cursor:hand;"));
            detailsBtn.setOnAction(ev->RetailerView.content.getChildren().setAll(
                orderInvoiceDetailPage(num, wholesalerName, cartEntries, invoiceTotal, items, invoices)
            ));

            invHeader.getChildren().addAll(invIcon,invInfo,invTotalLbl,statusBadge,detailsBtn);
            invCard.getChildren().add(invHeader);
            page.getChildren().add(invCard);
            invoiceNum++;
        }

        // الإجمالي الكلي
        if(byW.size()>1){
            HBox tr=new HBox();tr.setPadding(new Insets(12,16,12,16));
            tr.setStyle(ThemeManager.cardStyle()+"-fx-border-color:#00e5a055;-fx-border-width:1;-fx-background-radius:10;");
            Label tl=new Label("💰 الإجمالي الكلي ("+byW.size()+" فواتير):");tl.setStyle("-fx-font-size:14px;-fx-font-weight:bold;-fx-text-fill:"+ThemeManager.TEXT1()+";");
            Region sp3=new Region();HBox.setHgrow(sp3,Priority.ALWAYS);
            Label tv=new Label(String.format("%.2f دج",grandTotal));tv.setStyle("-fx-font-size:20px;-fx-font-weight:bold;-fx-text-fill:#00e5a0;");
            tr.getChildren().addAll(tl,sp3,tv);
            page.getChildren().add(tr);
        }

        Button homeBtn=new Button("🛍 تصفح المزيد");homeBtn.setPrefWidth(Double.MAX_VALUE);homeBtn.setPrefHeight(44);
        homeBtn.setStyle("-fx-background-color:"+ACCENT+";-fx-text-fill:#0f1117;-fx-font-size:13px;-fx-font-weight:bold;-fx-background-radius:10;-fx-cursor:hand;");
        homeBtn.setOnAction(e->RetailerView.content.getChildren().setAll(browsePage()));
        Button myOrdersBtn=new Button("📋 متابعة طلباتي");myOrdersBtn.setPrefWidth(Double.MAX_VALUE);myOrdersBtn.setPrefHeight(40);
        myOrdersBtn.setStyle("-fx-background-color:"+ThemeManager.BG3()+";-fx-text-fill:"+ThemeManager.TEXT1()+";-fx-font-size:13px;-fx-background-radius:10;-fx-cursor:hand;-fx-border-color:"+ThemeManager.BORDER()+";-fx-border-radius:10;-fx-border-width:1;");
        myOrdersBtn.setOnAction(e->RetailerView.content.getChildren().setAll(myOrdersTrackPage()));

        page.getChildren().addAll(0,List.of(ok,waitNote,invoicesTitle));
        page.getChildren().addAll(homeBtn,myOrdersBtn);
        return scroll(page);
    }

    // ── صفحة تفاصيل فاتورة مؤقتة واحدة ──────────────────────────────────
    private static ScrollPane orderInvoiceDetailPage(int num, String wholesalerName, List<CartEntry> cartEntries, double invoiceTotal, List<CartEntry> allItems, List<Invoice> allInvoices) {
        VBox page=new VBox(20);page.setPadding(new Insets(28));page.setStyle("-fx-background-color:"+ThemeManager.BG()+";");page.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);

        // ── زر الرجوع ──
        Button backBtn=new Button("→ رجوع للفواتير");
        backBtn.setStyle("-fx-background-color:"+ThemeManager.BG3()+";-fx-text-fill:"+ThemeManager.TEXT1()+";-fx-font-size:13px;-fx-font-weight:bold;-fx-background-radius:10;-fx-cursor:hand;-fx-border-color:"+ThemeManager.BORDER()+";-fx-border-radius:10;-fx-border-width:1;-fx-padding:8 16;");
        backBtn.setOnMouseEntered(e->backBtn.setStyle("-fx-background-color:"+ACCENT+"22;-fx-text-fill:"+ACCENT+";-fx-font-size:13px;-fx-font-weight:bold;-fx-background-radius:10;-fx-cursor:hand;-fx-border-color:"+ACCENT+"66;-fx-border-radius:10;-fx-border-width:1;-fx-padding:8 16;"));
        backBtn.setOnMouseExited(e->backBtn.setStyle("-fx-background-color:"+ThemeManager.BG3()+";-fx-text-fill:"+ThemeManager.TEXT1()+";-fx-font-size:13px;-fx-font-weight:bold;-fx-background-radius:10;-fx-cursor:hand;-fx-border-color:"+ThemeManager.BORDER()+";-fx-border-radius:10;-fx-border-width:1;-fx-padding:8 16;"));
        backBtn.setOnAction(e->RetailerView.content.getChildren().setAll(orderInvoicePage(allItems,allInvoices)));

        HBox topBar=new HBox();topBar.setAlignment(Pos.CENTER_RIGHT);
        Label pageTitle=new Label("🧾 تفاصيل فاتورة "+num);pageTitle.setStyle("-fx-font-size:20px;-fx-font-weight:bold;-fx-text-fill:"+ThemeManager.TEXT1()+";");
        Region topSp=new Region();HBox.setHgrow(topSp,Priority.ALWAYS);
        topBar.getChildren().addAll(pageTitle,topSp,backBtn);

        // ── بطاقة تفاصيل الفاتورة ──
        VBox invCard=new VBox(16);invCard.setPadding(new Insets(22));
        invCard.setStyle(ThemeManager.cardStyle()+"-fx-border-color:"+ACCENT+"55;-fx-border-width:1;-fx-background-radius:14;-fx-effect:dropshadow(gaussian,#00000018,6,0,0,2);");

        // رأس بطاقة التفاصيل
        HBox detHeader=new HBox(12);detHeader.setAlignment(Pos.CENTER_RIGHT);
        Label detIcon=new Label("🧾");detIcon.setStyle("-fx-font-size:28px;");
        VBox detInfo=new VBox(4);
        Label detTitle=new Label("فاتورة "+num);detTitle.setStyle("-fx-font-size:18px;-fx-font-weight:bold;-fx-text-fill:"+ThemeManager.TEXT1()+";");
        Label detDate=new Label("📅 "+java.time.LocalDate.now().toString());detDate.setStyle("-fx-font-size:12px;-fx-text-fill:"+ThemeManager.TEXT2()+";");
        detInfo.getChildren().addAll(detTitle,detDate);HBox.setHgrow(detInfo,Priority.ALWAYS);
        Label detStatus=new Label("⏳ بانتظار الموافقة");
        detStatus.setStyle("-fx-background-color:#fb923c22;-fx-text-fill:#fb923c;-fx-font-size:12px;-fx-font-weight:bold;-fx-padding:5 12;-fx-background-radius:10;");
        detHeader.getChildren().addAll(detIcon,detInfo,detStatus);

        // الأطراف
        HBox parties=new HBox(30);parties.setPadding(new Insets(4,0,4,0));
        VBox fromBox=new VBox(4,lbl("من:",ThemeManager.TEXT2(),11),lbl(wholesalerName,ThemeManager.TEXT1(),14),lbl("تاجر الجملة",ThemeManager.TEXT2(),10));
        VBox toBox  =new VBox(4,lbl("إلى:",ThemeManager.TEXT2(),11),lbl(Session.getName(),ThemeManager.TEXT1(),14),lbl("تاجر التجزئة",ThemeManager.TEXT2(),10));
        parties.getChildren().addAll(fromBox,toBox);

        // جدول المنتجات
        TableView<CartEntry> tbl=new TableView<>();tbl.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        tbl.setStyle(ThemeManager.tableStyle());tbl.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
        TableColumn<CartEntry,String> nameCol=new TableColumn<>("المنتج");nameCol.setCellValueFactory(r->new SimpleStringProperty(r.getValue().product.name));
        TableColumn<CartEntry,String> priceCol=new TableColumn<>("سعر الكيلو");priceCol.setCellValueFactory(r->new SimpleStringProperty(String.format("%.2f دج/كغ",r.getValue().product.pricePerKgTotal())));
        TableColumn<CartEntry,String> qtyCol=new TableColumn<>("الكمية");qtyCol.setCellValueFactory(r->new SimpleStringProperty(r.getValue().qty+" "+(r.getValue().product.boxType!=null?r.getValue().product.boxType:"صندوق")));
        TableColumn<CartEntry,String> totCol=new TableColumn<>("الإجمالي");totCol.setCellValueFactory(r->new SimpleStringProperty(String.format("%.2f دج",r.getValue().product.retailPrice()*r.getValue().qty)));
        tbl.getColumns().addAll(nameCol,priceCol,qtyCol,totCol);
        for(TableColumn<?,?> c:tbl.getColumns()) c.setStyle("-fx-alignment:CENTER_RIGHT;");
        cartEntries.forEach(tbl.getItems()::add);
        int rows=cartEntries.size();
        tbl.setMinHeight(30+(rows*44)+4);tbl.setPrefHeight(30+(rows*44)+4);tbl.setMaxHeight(30+(rows*44)+4);

        // مجموع هذه الفاتورة
        HBox totalRow=new HBox();totalRow.setPadding(new Insets(10,0,0,0));
        totalRow.setStyle("-fx-border-color:"+ACCENT+"33;-fx-border-width:1 0 0 0;");
        Label totLbl=new Label("مجموع هذه الفاتورة:");totLbl.setStyle("-fx-font-size:14px;-fx-font-weight:bold;-fx-text-fill:"+ThemeManager.TEXT1()+";");
        Region tsp=new Region();HBox.setHgrow(tsp,Priority.ALWAYS);
        Label totVal=new Label(String.format("%.2f دج",invoiceTotal));totVal.setStyle("-fx-font-size:17px;-fx-font-weight:bold;-fx-text-fill:"+ACCENT+";");
        totalRow.getChildren().addAll(totLbl,tsp,totVal);

        invCard.getChildren().addAll(detHeader,new Separator(),parties,new Separator(),tbl,totalRow);
        page.getChildren().addAll(topBar,invCard);
        return scroll(page);
    }

    // ══════════════════════════════════════════════════════════
    //  الإعدادات
    // ══════════════════════════════════════════════════════════
    public static ScrollPane settingsPage() {
        com.market.model.UserAccount acc = Session.get();
        VBox page = new VBox(20); page.setPadding(new Insets(24));
        page.setStyle("-fx-background-color:" + ThemeManager.BG() + ";");
        page.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);

        HBox titleRow = new HBox(10); titleRow.setAlignment(Pos.CENTER_RIGHT);
        Label t = new Label("⚙ الإعدادات");
        t.setStyle("-fx-font-size:22px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";");
        titleRow.getChildren().add(t);

        // ══ 1. معلومات الحساب ══
        VBox accCard = sectionCard("🧑 معلومات الحساب");

        // شارة الدور فقط (بدون أيقونة)
        Label roleLabel = new Label("تاجر تجزئة");
        roleLabel.setStyle("-fx-background-color:" + ACCENT + "22;-fx-text-fill:" + ACCENT
                        + ";-fx-font-size:12px;-fx-font-weight:bold;-fx-padding:3 10;-fx-background-radius:20;");
        VBox avatarBox = new VBox(6, roleLabel);
        avatarBox.setAlignment(Pos.CENTER); avatarBox.setPadding(new Insets(0, 0, 8, 0));
        accCard.getChildren().add(avatarBox);

        TextField nameField = new TextField(acc != null ? acc.fullName : "");
        nameField.setPrefHeight(38); nameField.setStyle(ThemeManager.fieldStyle());
        TextField userField = new TextField(acc != null ? acc.username : "");
        userField.setEditable(false);
        userField.setStyle(ThemeManager.fieldStyle() + "-fx-opacity:0.6;");
        TextField phoneField = fld("رقم الهاتف");
        phoneField.setText(acc != null && acc.phone != null ? acc.phone : "");
        TextField emailField = fld("البريد الإلكتروني");

        Button saveAcc = new Button("💾 حفظ التغييرات");
        saveAcc.setPrefWidth(Double.MAX_VALUE); saveAcc.setPrefHeight(40);
        saveAcc.setStyle("-fx-background-color:" + ACCENT + ";-fx-text-fill:#0f1117;-fx-font-size:13px;"
                       + "-fx-font-weight:bold;-fx-background-radius:8;-fx-cursor:hand;");
        saveAcc.setOnAction(e -> {
            if (acc != null) {
                if (!nameField.getText().trim().isEmpty()) acc.fullName = nameField.getText().trim();
                if (!phoneField.getText().trim().isEmpty()) acc.phone   = phoneField.getText().trim();
            }
            new Alert(Alert.AlertType.INFORMATION, "✅ تم حفظ التغييرات!").showAndWait();
        });

        String lStyle = "-fx-font-size:12px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT2() + ";";
        accCard.getChildren().addAll(
            new VBox(5, styledLbl2("الاسم الكامل", lStyle), nameField),
            new VBox(5, styledLbl2("اسم المستخدم", lStyle), userField),
            new VBox(5, styledLbl2("رقم الهاتف", lStyle), phoneField),
            new VBox(5, styledLbl2("البريد الإلكتروني", lStyle), emailField),
            saveAcc
        );

        // ══ 2. إعدادات الإشعارات ══
        VBox notifBox = sectionCard("🔔 إعدادات الإشعارات");
        String uid2 = acc != null ? acc.username : "";
        Label notifDesc = new Label("فعّل أو عطّل الإشعارات الخاصة بك — لا يؤثر على بقية المستخدمين");
        notifDesc.setStyle("-fx-text-fill:" + ThemeManager.TEXT2() + ";-fx-font-size:12px;");
        notifDesc.setWrapText(true);

        HBox rowOrderConfirmed = makeNotifSwitchRow("✅ إشعار عند قبول أو رفض طلبك",   uid2, SharedData.NOTIF_ORDER_CONFIRMED);
        HBox rowNewProduct     = makeNotifSwitchRow("📦 إشعار عند وصول منتج جديد",      uid2, SharedData.NOTIF_NEW_PRODUCT);

        notifBox.getChildren().addAll(notifDesc, new Separator(), rowOrderConfirmed, rowNewProduct);

        // ══ تسجيل الخروج ══
        Button logoutBtn = new Button("← تسجيل الخروج");
        logoutBtn.setPrefWidth(Double.MAX_VALUE); logoutBtn.setPrefHeight(42);
        logoutBtn.setStyle("-fx-background-color:#ff6b6b22;-fx-text-fill:#ff6b6b;-fx-font-size:13px;"
                         + "-fx-font-weight:bold;-fx-background-radius:10;-fx-cursor:hand;"
                         + "-fx-border-color:#ff6b6b44;-fx-border-radius:10;-fx-border-width:1;");
        logoutBtn.setOnAction(e -> { Session.clear(); SelectionView.show(); });

        page.getChildren().addAll(titleRow, accCard, notifBox, logoutBtn);
        return scroll(page);
    }

    private static Label styledLbl2(String text, String style) {
        Label l = new Label(text); l.setStyle(style); return l;
    }

    private static HBox makeNotifSwitchRow(String label, String uid, String type) {
        boolean enabled = SharedData.isNotifEnabled(uid, type);
        HBox row = new HBox(12);
        row.setAlignment(Pos.CENTER_LEFT);
        row.setNodeOrientation(javafx.geometry.NodeOrientation.RIGHT_TO_LEFT);
        row.setPadding(new Insets(8, 4, 8, 4));
        javafx.scene.control.ToggleButton sw = new javafx.scene.control.ToggleButton(enabled ? "مفعّل" : "معطّل");
        sw.setSelected(enabled);
        String onStyle  = "-fx-background-color:" + ACCENT + "33;-fx-text-fill:" + ACCENT
                        + ";-fx-font-size:11px;-fx-font-weight:bold;-fx-background-radius:20;-fx-padding:4 12;-fx-cursor:hand;"
                        + "-fx-border-color:" + ACCENT + "66;-fx-border-radius:20;-fx-border-width:1;";
        String offStyle = "-fx-background-color:" + ThemeManager.BG3() + ";-fx-text-fill:" + ThemeManager.TEXT2()
                        + ";-fx-font-size:11px;-fx-background-radius:20;-fx-padding:4 12;-fx-cursor:hand;"
                        + "-fx-border-color:" + ThemeManager.BORDER() + ";-fx-border-radius:20;-fx-border-width:1;";
        sw.setStyle(enabled ? onStyle : offStyle);
        sw.selectedProperty().addListener((o, v, n) -> {
            SharedData.setNotif(uid, type, n);
            sw.setText(n ? "مفعّل" : "معطّل");
            sw.setStyle(n ? onStyle : offStyle);
        });
        Label lbl = new Label(label);
        lbl.setStyle("-fx-text-fill:" + ThemeManager.TEXT1() + ";-fx-font-size:13px;");
        HBox.setHgrow(lbl, Priority.ALWAYS);
        row.getChildren().addAll(sw, lbl);
        return row;
    }

    // ══════════════════════════════════════════════════════════
    //  HELPERS
    // ══════════════════════════════════════════════════════════
    private static <T> TableView<T> styledTable(){
        TableView<T> t=new TableView<>();
        t.setStyle(ThemeManager.tableStyle());
        t.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
        t.setMinHeight(100); t.setPrefHeight(Region.USE_COMPUTED_SIZE); t.setMaxHeight(Double.MAX_VALUE);
        VBox.setVgrow(t, Priority.ALWAYS);
        t.setFixedCellSize(44);
        Label ph=new Label("لا توجد بيانات");
        ph.setStyle("-fx-text-fill:"+ThemeManager.TEXT2()+";-fx-font-size:13px;");
        t.setPlaceholder(ph);
        t.setRowFactory(tv -> {
            TableRow<T> row = new TableRow<>();
            row.setPrefHeight(44);
            row.setStyle("-fx-padding:8 0;");
            return row;
        });
        // auto-adjust height to show all rows
        t.itemsProperty().addListener((obs, oldItems, newItems) -> updateTableHeight(t));
        t.getItems().addListener((javafx.collections.ListChangeListener<T>) c -> updateTableHeight(t));
        return t;
    }

    private static <T> void updateTableHeight(TableView<T> t) {
        int rows = t.getItems().size();
        double headerHeight = 30;
        double rowHeight = 44;
        double newHeight = headerHeight + (rows * rowHeight) + 4;
        double minH = 100;
        double finalH = Math.max(minH, newHeight);
        t.setMinHeight(finalH);
        t.setPrefHeight(finalH);
        t.setMaxHeight(finalH);
    }
    private static <T> TableColumn<T,String> col(String h,java.util.function.Function<T,String> fn){TableColumn<T,String> c=new TableColumn<>(h);c.setCellValueFactory(r->new SimpleStringProperty(fn.apply(r.getValue())));c.setStyle("-fx-alignment:CENTER_RIGHT;");c.setCellFactory(cc->new TableCell<>(){@Override protected void updateItem(String v,boolean e){super.updateItem(v,e);if(e||v==null){setText(null);return;}setText(v);setAlignment(Pos.CENTER_RIGHT);setStyle("-fx-text-fill:"+ThemeManager.TEXT1()+";-fx-font-family:'"+ThemeManager.FONT+"';-fx-font-size:13px;");}});return c;}
    private static CheckBox makeNotifCb2(String label, String uid, String type){
        CheckBox cb=new CheckBox(label);
        cb.setSelected(SharedData.isNotifEnabled(uid,type));
        cb.setStyle("-fx-text-fill:"+ThemeManager.TEXT1()+";-fx-font-size:13px;");
        cb.selectedProperty().addListener((o,v,n)->SharedData.setNotif(uid,type,n));
        return cb;
    }
    private static VBox kpiCard(String icon,String label,String value,String color){VBox c=new VBox(6);c.setPadding(new Insets(14,16,14,16));c.setStyle(ThemeManager.cardStyle());HBox.setHgrow(c,Priority.ALWAYS);HBox top=new HBox(10);top.setAlignment(Pos.CENTER_RIGHT);Label il=new Label(icon);il.setStyle("-fx-font-size:16px;-fx-background-color:"+color+"22;-fx-padding:6;-fx-background-radius:6;");Label vl=new Label(value);vl.setStyle("-fx-font-size:17px;-fx-font-weight:bold;-fx-text-fill:"+ThemeManager.TEXT1()+";");top.getChildren().addAll(vl,il);Label ll=new Label(label);ll.setStyle("-fx-font-size:12px;-fx-text-fill:"+ThemeManager.TEXT2()+";");c.getChildren().addAll(top,ll);return c;}
    private static VBox sectionCard(String title){VBox c=new VBox(12);c.setPadding(new Insets(16));c.setStyle(ThemeManager.cardStyle());Label t=new Label(title);t.setStyle("-fx-font-size:15px;-fx-font-weight:bold;-fx-text-fill:"+ThemeManager.TEXT1()+";");c.getChildren().add(t);return c;}
    private static VBox card(javafx.scene.Node n){VBox c=new VBox(n);c.setStyle(ThemeManager.cardStyle()+"-fx-padding:4;");VBox.setVgrow(c,Priority.ALWAYS);return c;}
    private static Label lbl(String text,String color,int size){Label l=new Label(text);l.setStyle("-fx-text-fill:"+color+";-fx-font-size:"+size+"px;");return l;}
    private static Button qBtn(String t){Button b=new Button(t);b.setStyle("-fx-background-color:"+ThemeManager.BG3()+";-fx-text-fill:"+ThemeManager.TEXT1()+";-fx-font-size:14px;-fx-background-radius:6;-fx-padding:2 10;-fx-cursor:hand;");return b;}
    private static TextField fld(String p){TextField f=new TextField();f.setPromptText(p);f.setPrefHeight(38);f.setStyle(ThemeManager.fieldStyle());return f;}
    private static VBox fldBox(String label,javafx.scene.control.Control ctrl){Label l=new Label(label);l.setStyle("-fx-font-size:12px;-fx-font-weight:bold;-fx-text-fill:"+ThemeManager.TEXT2()+";");VBox b=new VBox(5,l,ctrl);HBox.setHgrow(b,Priority.ALWAYS);return b;}
    private static ToggleButton filterBtn(String text,ToggleGroup tg){ToggleButton tb=new ToggleButton(text);tb.setToggleGroup(tg);String base="-fx-background-color:"+ThemeManager.BG3()+";-fx-text-fill:"+ThemeManager.TEXT2()+";-fx-background-radius:8;-fx-padding:5 14;-fx-cursor:hand;";String active="-fx-background-color:"+ACCENT+";-fx-text-fill:#0f1117;-fx-font-weight:bold;-fx-background-radius:8;-fx-padding:5 14;-fx-cursor:hand;";tb.setStyle(base);tb.selectedProperty().addListener((o,v,n)->tb.setStyle(n?active:base));return tb;}
    private static ScrollPane scroll(VBox page){ScrollPane s=new ScrollPane(page);s.setFitToWidth(true);s.setFitToHeight(true);s.setMaxSize(Double.MAX_VALUE,Double.MAX_VALUE);s.setStyle("-fx-background-color:"+ThemeManager.BG()+";-fx-background:"+ThemeManager.BG()+";");return s;}
    public static ScrollPane cartPage(){return browsePage();}
    public static ScrollPane myOrdersPage(){return dashboardPage();}
    public static ScrollPane invoicesHistoryPage(){return dashboardPage();}
    public static ScrollPane searchWholesalerPage(){return browsePage();}
    public static ScrollPane searchPage(String q){CART.clear();return browsePage();}

    // ══════════════════════════════════════════════════════════
    //  صفحة تقاريري — تاجر التجزئة
    // ══════════════════════════════════════════════════════════
    public static ScrollPane reportsPage() {
        String uid  = Session.get().username;
        String name = Session.getName();
        VBox page = new VBox(20);
        page.setPadding(new Insets(24));
        page.setStyle("-fx-background-color:" + ThemeManager.BG() + ";");
        page.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);

        // ── شريط العنوان + التصدير ─────────────────────────────
        HBox titleRow = new HBox(12);
        titleRow.setAlignment(Pos.CENTER_RIGHT);
        titleRow.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
        Label title = new Label("📊 تقاريري");
        title.setStyle("-fx-font-size:22px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";");
        Region sp = new Region(); HBox.setHgrow(sp, Priority.ALWAYS);

        ToggleGroup rFilterTg = new ToggleGroup();
        String rBase = "-fx-background-color:" + ThemeManager.BG3() + ";-fx-text-fill:" + ThemeManager.TEXT2() + ";-fx-background-radius:8;-fx-padding:6 14;-fx-cursor:hand;";
        String rAct  = "-fx-background-color:" + ACCENT + ";-fx-text-fill:#0f1117;-fx-font-weight:bold;-fx-background-radius:8;-fx-padding:6 14;-fx-cursor:hand;";
        ToggleButton rDayBtn = new ToggleButton("اليوم"); rDayBtn.setToggleGroup(rFilterTg); rDayBtn.setStyle(rBase);
        ToggleButton rWeekBtn = new ToggleButton("الأسبوع"); rWeekBtn.setToggleGroup(rFilterTg); rWeekBtn.setStyle(rBase);
        ToggleButton rMonthBtn = new ToggleButton("الشهر"); rMonthBtn.setToggleGroup(rFilterTg); rMonthBtn.setStyle(rBase);
        ToggleButton rYearBtn = new ToggleButton("السنة"); rYearBtn.setToggleGroup(rFilterTg); rYearBtn.setStyle(rBase);
        for (ToggleButton tb : new ToggleButton[]{rDayBtn, rWeekBtn, rMonthBtn, rYearBtn})
            tb.selectedProperty().addListener((o, v, n) -> tb.setStyle(n ? rAct : rBase));
        rDayBtn.setSelected(true);
        HBox rFilterBar = new HBox(6, rDayBtn, rWeekBtn, rMonthBtn, rYearBtn);
        rFilterBar.setStyle("-fx-background-color:" + ThemeManager.BG2() + ";-fx-background-radius:10;-fx-border-color:" + ThemeManager.BORDER() + ";-fx-border-radius:10;-fx-border-width:1;-fx-padding:5 10;");

        Button exportBtn = new Button("  تصدير PDF");
        exportBtn.setGraphic(IkonHelper.icon("fas-file-pdf", 14, ACCENT));
        exportBtn.setStyle("-fx-background-color:" + ACCENT + "22;-fx-text-fill:" + ACCENT + ";-fx-font-size:12px;-fx-font-weight:bold;-fx-background-radius:8;-fx-padding:8 14;-fx-cursor:hand;-fx-border-color:" + ACCENT + "55;-fx-border-radius:8;-fx-border-width:1;");
        exportBtn.setOnAction(e -> {
            try {
                ReportExporter.Period p = switch(((ToggleButton) rFilterTg.getSelectedToggle()).getText()) {
                    case "اليوم"   -> ReportExporter.Period.DAY;
                    case "الأسبوع" -> ReportExporter.Period.WEEK;
                    case "السنة"   -> ReportExporter.Period.YEAR;
                    default        -> ReportExporter.Period.MONTH;
                };
                ReportExporter.exportRetailerReport(uid, name, p);
            } catch (Exception ex) {
                new Alert(Alert.AlertType.ERROR, ex.getMessage()).showAndWait();
            }
        });

        titleRow.getChildren().addAll(title, sp, rFilterBar, exportBtn);

        // ── Data sources ─────────────────────────────────────
        List<Invoice> myInvoices = SharedData.invoices.stream()
            .filter(i -> i.toName.equals(name) || i.fromName.equals(name))
            .collect(java.util.stream.Collectors.toList());
        List<Order> myOrders = SharedData.orders.stream()
            .filter(o -> o.retailerId.equals(uid) || o.retailerName.equals(name))
            .collect(java.util.stream.Collectors.toList());

        // ── حاوية ديناميكية تتغير بتغيير الفلتر ─────────────
        VBox dynamicBody = new VBox(20);
        dynamicBody.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);

        Runnable buildDyn = () -> {
            dynamicBody.getChildren().clear();
            Toggle selTg2 = rFilterTg.getSelectedToggle();
            String period2 = selTg2 != null ? ((ToggleButton)selTg2).getText() : "الشهر";
            String pLbl = switch(period2) {
                case "اليوم" -> "اليوم"; case "الأسبوع" -> "هذا الأسبوع";
                case "السنة" -> "هذه السنة"; default -> "هذا الشهر";
            };
            title.setText("📊 تقاريري — " + pLbl);

            java.time.LocalDate now2 = java.time.LocalDate.now();
            java.time.LocalDate from2 = switch(period2) {
                case "اليوم"   -> now2;
                case "الأسبوع" -> now2.minusDays(6);
                case "السنة"   -> now2.withDayOfYear(1);
                default        -> now2.withDayOfMonth(1);
            };
            final java.time.LocalDate fFrom2 = from2;

            double periodSpent = myInvoices.stream()
                .filter(i -> { try { return !java.time.LocalDate.parse(i.date.length()>10?i.date.substring(0,10):i.date).isBefore(fFrom2); } catch(Exception e2) { return false; } })
                .mapToDouble(i -> i.amount).sum();
            double totalSpent = myInvoices.stream().mapToDouble(i -> i.amount).sum();
            long periodOrders = myOrders.stream()
                .filter(o -> { try { return !java.time.LocalDate.parse(o.date.length()>10?o.date.substring(0,10):o.date).isBefore(fFrom2); } catch(Exception e2) { return false; } })
                .count();
            long completedOrders = myOrders.stream().filter(o -> o.status.equals("مكتمل")).count();
            long pendingOrders   = myOrders.stream().filter(o -> !o.status.equals("مكتمل")).count();

            HBox kpiRow1 = new HBox(14); kpiRow1.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
            kpiRow1.getChildren().addAll(
                kpiCard("💰", "مشتريات " + pLbl,    String.format("%.0f دج", periodSpent), "#a78bfa"),
                kpiCard("📈", "إجمالي مشترياتي",    String.format("%.0f دج", totalSpent),  "#4d9fff"),
                kpiCard("🛒", "طلبات " + pLbl,       String.valueOf(periodOrders),           "#fb923c")
            );
            HBox kpiRow2 = new HBox(14); kpiRow2.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
            kpiRow2.getChildren().addAll(
                kpiCard("✅", "طلبات مكتملة",   String.valueOf(completedOrders), "#00e5a0"),
                kpiCard("⏳", "طلبات معلقة",    String.valueOf(pendingOrders),   "#ff6b6b"),
                kpiCard("🧾", "إجمالي فواتيري", String.valueOf(myInvoices.size()),"#facc15"),
                kpiCard("📦", "منتجات اشتريتها", String.valueOf(
                    myOrders.stream().flatMap(o -> o.items.stream()).map(i -> i.productName).distinct().count()
                ), "#38bdf8")
            );
            dynamicBody.getChildren().addAll(kpiRow1, kpiRow2);

            // ── أكثر تجار الجملة تعاملاً (مفلتر حسب الفترة) ────────────────────────
            List<Order> periodOrdersFiltered = myOrders.stream()
                .filter(o -> { try { return !java.time.LocalDate.parse(o.date.length()>10?o.date.substring(0,10):o.date).isBefore(fFrom2); } catch(Exception e2) { return false; } })
                .collect(java.util.stream.Collectors.toList());

            VBox wCard = sectionCard("🏪 تجار الجملة الأكثر تعاملاً — " + pLbl);
            java.util.Map<String, Double> wTotals = new java.util.LinkedHashMap<>();
            for (Order o : periodOrdersFiltered) wTotals.merge(o.wholesalerName, o.totalAmount, Double::sum);
            java.util.List<java.util.Map.Entry<String,Double>> topW = new java.util.ArrayList<>(wTotals.entrySet());
            topW.sort((a, b) -> Double.compare(b.getValue(), a.getValue()));
            if (topW.isEmpty()) {
                wCard.getChildren().add(lbl("لا توجد بيانات في هذه الفترة", ThemeManager.TEXT2(), 13));
            } else {
                for (int i = 0; i < Math.min(5, topW.size()); i++) {
                    java.util.Map.Entry<String,Double> e = topW.get(i);
                    HBox row = new HBox(10); row.setAlignment(Pos.CENTER_RIGHT);
                    Label rank = new Label("#" + (i+1));
                    rank.setStyle("-fx-font-size:12px;-fx-font-weight:bold;-fx-text-fill:" + ACCENT + ";-fx-min-width:24;");
                    Label wName = new Label(e.getKey());
                    wName.setStyle("-fx-font-size:13px;-fx-text-fill:" + ThemeManager.TEXT1() + ";");
                    Region rowSp = new Region(); HBox.setHgrow(rowSp, Priority.ALWAYS);
                    Label amt = new Label(String.format("%.2f دج", e.getValue()));
                    amt.setStyle("-fx-font-size:13px;-fx-font-weight:bold;-fx-text-fill:#4d9fff;");
                    row.getChildren().addAll(rank, wName, rowSp, amt);
                    wCard.getChildren().add(row);
                }
            }

            // ── طلباتي — بطاقات تتغير بالفلتر ───────────────
            VBox ordersCard = sectionCard("🧾 طلباتي — " + pLbl);
            List<Order> filteredOrders = periodOrdersFiltered.stream()
                .sorted((a, b) -> b.id.compareTo(a.id))
                .collect(java.util.stream.Collectors.toList());

            if (filteredOrders.isEmpty()) {
                Label emptyLbl = new Label("لا توجد طلبات في هذه الفترة");
                emptyLbl.setStyle("-fx-text-fill:" + ThemeManager.TEXT2() + ";-fx-font-size:13px;-fx-padding:10;");
                ordersCard.getChildren().add(emptyLbl);
            } else {
                FlowPane cardsFlow = new FlowPane(12, 12);
                cardsFlow.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
                cardsFlow.setPrefWrapLength(Double.MAX_VALUE);
                cardsFlow.setPadding(new Insets(8, 0, 4, 0));
                for (Order o : filteredOrders) {
                    String statusColor = o.status.equals("مكتمل") ? "#00e5a0"
                        : o.status.equals("قيد الانتظار") ? "#fb923c" : "#ff6b6b";
                    String statusIcon  = o.status.equals("مكتمل") ? "✅"
                        : o.status.equals("قيد الانتظار") ? "⏳" : "❌";

                    VBox oCard = new VBox(8);
                    oCard.setPadding(new Insets(14, 16, 14, 16));
                    oCard.setPrefWidth(230);
                    oCard.setStyle(ThemeManager.cardStyle()
                        + "-fx-border-color:" + statusColor + "55;"
                        + "-fx-border-width:1;-fx-border-radius:10;-fx-background-radius:10;");

                    HBox cardHead = new HBox(8); cardHead.setAlignment(Pos.CENTER_RIGHT);
                    Label ordId = new Label(o.id);
                    ordId.setStyle("-fx-font-size:12px;-fx-font-weight:bold;-fx-text-fill:" + ACCENT + ";");
                    Region hsp2 = new Region(); HBox.setHgrow(hsp2, Priority.ALWAYS);
                    Label statusLbl = new Label(statusIcon + " " + o.status);
                    statusLbl.setStyle("-fx-font-size:12px;-fx-font-weight:bold;-fx-text-fill:" + statusColor
                        + ";-fx-background-color:" + statusColor + "22;-fx-padding:2 7;-fx-background-radius:6;");
                    cardHead.getChildren().addAll(ordId, hsp2, statusLbl);

                    Label whoLbl = new Label("🏪 " + o.wholesalerName);
                    whoLbl.setStyle("-fx-font-size:12px;-fx-text-fill:" + ThemeManager.TEXT1() + ";-fx-padding:12 8;");
                    whoLbl.setWrapText(true);

                    Label productsLbl = new Label("📦 " + o.itemsSummary());
                    productsLbl.setStyle("-fx-font-size:12px;-fx-text-fill:" + ThemeManager.TEXT2() + ";");
                    productsLbl.setWrapText(true);

                    HBox amtRow = new HBox(); amtRow.setAlignment(Pos.CENTER_RIGHT);
                    Label dateLbl = new Label("📅 " + o.date);
                    dateLbl.setStyle("-fx-font-size:12px;-fx-text-fill:" + ThemeManager.TEXT2() + ";");
                    Region amtSp = new Region(); HBox.setHgrow(amtSp, Priority.ALWAYS);
                    Label amtLbl = new Label(String.format("%.2f دج", o.totalAmount));
                    amtLbl.setStyle("-fx-font-size:14px;-fx-font-weight:bold;-fx-text-fill:" + ACCENT + ";");
                    amtRow.getChildren().addAll(dateLbl, amtSp, amtLbl);

                    oCard.getChildren().addAll(cardHead, whoLbl, productsLbl, amtRow);
                    cardsFlow.getChildren().add(oCard);
                }
                ordersCard.getChildren().add(cardsFlow);
            }

            dynamicBody.getChildren().addAll(wCard, ordersCard);
        }; // end buildDyn

        buildDyn.run();
        rFilterTg.selectedToggleProperty().addListener((o, v, n) -> { if (n != null) buildDyn.run(); });
        exportBtn.setOnAction(e -> {
            try {
                ReportExporter.Period p = switch(((ToggleButton) rFilterTg.getSelectedToggle()).getText()) {
                    case "اليوم"   -> ReportExporter.Period.DAY;
                    case "الأسبوع" -> ReportExporter.Period.WEEK;
                    case "السنة"   -> ReportExporter.Period.YEAR;
                    default        -> ReportExporter.Period.MONTH;
                };
                ReportExporter.exportRetailerReport(uid, name, p);
            } catch (Exception ex) { new Alert(Alert.AlertType.ERROR, ex.getMessage()).showAndWait(); }
        });

        page.getChildren().addAll(titleRow, dynamicBody);
        return scroll(page);
    }

    // صفحة متابعة الطلبات — مع تعديل وحذف للطلبات قبل القبول
    public static ScrollPane myOrdersTrackPage() {
        String uid  = Session.get().username;
        String name = Session.getName();

        VBox page = new VBox(0);
        page.setStyle("-fx-background-color:" + ThemeManager.BG() + ";");
        VBox.setVgrow(page, Priority.ALWAYS);
        page.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);

        // ── شريط العنوان ─────────────────────────────────────
        HBox topBar = new HBox(12);
        topBar.setPadding(new Insets(14, 20, 14, 20));
        topBar.setAlignment(Pos.CENTER_LEFT);
        topBar.setStyle("-fx-background-color:" + ThemeManager.BG2() + ";-fx-border-color:" + ThemeManager.BORDER() + ";-fx-border-width:0 0 1 0;");
        topBar.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
        Label title = new Label("📋 متابعة طلباتي");
        title.setStyle("-fx-font-size:18px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";");
        TextField searchFld = new TextField();
        searchFld.setPromptText("🔍 بحث...");
        searchFld.setPrefHeight(34);
        searchFld.setPrefWidth(200);
        searchFld.setStyle(ThemeManager.fieldStyle());
        Region sp = new Region(); HBox.setHgrow(sp, Priority.ALWAYS);
        topBar.getChildren().addAll(title, sp, searchFld);

        // ── الجدول ────────────────────────────────────────────
        TableView<Order> tbl = styledTable();
        tbl.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);

        // عمود الحالة ملوّن
        TableColumn<Order, Void> statusCol = new TableColumn<>("الحالة");
        statusCol.setCellFactory(c -> new TableCell<>() {
            @Override protected void updateItem(Void v, boolean e) {
                super.updateItem(v, e);
                if (e || getTableRow() == null || getTableRow().getItem() == null) { setGraphic(null); return; }
                String s  = getTableRow().getItem().status;
                String bg = s.equals("مكتمل") ? "#00e5a022" : s.equals("قيد الانتظار") ? "#fb923c22" : "#ff6b6b22";
                String fg = s.equals("مكتمل") ? "#00e5a0"   : s.equals("قيد الانتظار") ? "#fb923c"   : "#ff6b6b";
                String icon = s.equals("مكتمل") ? "✅" : s.equals("قيد الانتظار") ? "⏳" : "❌";
                Label l = new Label(icon + " " + s);
                l.setStyle("-fx-background-color:" + bg + ";-fx-text-fill:" + fg + ";-fx-font-size:12px;-fx-font-weight:bold;-fx-padding:3 8;-fx-background-radius:6;");
                setGraphic(l); setText(null);
            }
        });

        // عمود الإجراءات (تعديل + حذف — معطّل بعد القبول)
        TableColumn<Order, Void> actionsCol = new TableColumn<>("إجراءات");
        actionsCol.setMinWidth(190);
        actionsCol.setCellFactory(c -> new TableCell<>() {
            // زر تعديل الطلب مع أيقونة ونص واضح
            private final Button editBtn   = new Button("تعديل الطلب");
            private final Button deleteBtn = new Button("حذف");
            private final HBox   box       = new HBox(8, editBtn, deleteBtn);
            {
                box.setAlignment(Pos.CENTER);
                box.setPadding(new Insets(4, 0, 4, 0));

                // أيقونات الأزرار
                editBtn.setGraphic(IkonHelper.icon("fas-edit", 13, "#4d9fff"));
                deleteBtn.setGraphic(IkonHelper.icon("fas-trash-alt", 13, "#ff6b6b"));

                // أسلوب زر التعديل البنفسجي/الأزرق
                String eBase = "-fx-background-color:#4d9fff22;-fx-text-fill:#4d9fff;" +
                    "-fx-background-radius:10;-fx-border-color:#4d9fff55;" +
                    "-fx-border-radius:10;-fx-border-width:1.5;" +
                    "-fx-padding:6 14;-fx-cursor:hand;-fx-font-size:12px;-fx-font-weight:bold;";
                String eHover = "-fx-background-color:#4d9fff38;-fx-text-fill:#4d9fff;" +
                    "-fx-background-radius:10;-fx-border-color:#4d9fff;" +
                    "-fx-border-radius:10;-fx-border-width:2;" +
                    "-fx-padding:6 14;-fx-cursor:hand;-fx-font-size:12px;-fx-font-weight:bold;" +
                    "-fx-effect:dropshadow(gaussian,#4d9fff44,8,0,0,2);";

                // أسلوب زر الحذف الأحمر الفاتح
                String dBase = "-fx-background-color:#ff6b6b18;-fx-text-fill:#ff6b6b;" +
                    "-fx-background-radius:10;-fx-border-color:#ff6b6b44;" +
                    "-fx-border-radius:10;-fx-border-width:1.5;" +
                    "-fx-padding:6 14;-fx-cursor:hand;-fx-font-size:12px;-fx-font-weight:bold;";
                String dHover = "-fx-background-color:#ff6b6b30;-fx-text-fill:#ff6b6b;" +
                    "-fx-background-radius:10;-fx-border-color:#ff6b6b;" +
                    "-fx-border-radius:10;-fx-border-width:2;" +
                    "-fx-padding:6 14;-fx-cursor:hand;-fx-font-size:12px;-fx-font-weight:bold;" +
                    "-fx-effect:dropshadow(gaussian,#ff6b6b44,8,0,0,2);";

                editBtn.setStyle(eBase);
                deleteBtn.setStyle(dBase);

                // تأثير Hover
                editBtn.setOnMouseEntered(e -> editBtn.setStyle(eHover));
                editBtn.setOnMouseExited(e  -> editBtn.setStyle(eBase));
                deleteBtn.setOnMouseEntered(e -> deleteBtn.setStyle(dHover));
                deleteBtn.setOnMouseExited(e  -> deleteBtn.setStyle(dBase));

                // ── تعديل الطلب ──
                editBtn.setOnAction(e -> {
                    Order order = getTableRow().getItem();
                    if (order == null || !"قيد الانتظار".equals(order.status)) return;
                    showEditOrderDialog(order, () -> {
                        // تحديث فوري بعد التعديل
                        SharedData.notifyOrderUpdated();
                        refreshOrdersTable(tbl, uid, searchFld.getText());
                    });
                });

                // ── حذف الطلب ──
                deleteBtn.setOnAction(e -> {
                    Order order = getTableRow().getItem();
                    if (order == null || !"قيد الانتظار".equals(order.status)) return;
                    Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
                    confirm.setTitle("حذف الطلب");
                    confirm.setHeaderText("❌ هل تريد حذف الطلب " + order.id + "؟");
                    confirm.setContentText("لا يمكن التراجع عن هذا الإجراء.");
                    confirm.showAndWait().ifPresent(res -> {
                        if (res == ButtonType.OK) {
                            // ✅ إصلاح: التحقق من أن الطلب لا يزال موجوداً قبل إعادة الكمية لمنع التكرار
                            boolean stillExists = SharedData.orders.stream().anyMatch(o -> o.id.equals(order.id));
                            if (!stillExists) return;
                            // إعادة الكمية المحجوزة وحفظها في قاعدة البيانات (مرة واحدة فقط)
                            for (Order.OrderItem oi : order.items) {
                                SharedData.products.stream()
                                    .filter(p -> p.id.equals(oi.productId))
                                    .findFirst()
                                    .ifPresent(p -> {
                                        p.reservedQuantity = Math.max(0, p.reservedQuantity - oi.quantity);
                                        SupabaseSync.updateProductStock(p);
                                    });
                            }
                            // ✅ إصلاح: حذف ناعم — يُعدَّل في SQLite ويُجدول الحذف من Supabase
                            SupabaseSync.deleteOrder(order.id);
                            // ✅ إصلاح: إزالة الطلب من الذاكرة فوراً لمنع أي تكرار
                            SharedData.orders.removeIf(o -> o.id.equals(order.id));
                            // مزامنة فورية لإرسال الحذف إلى Supabase
                            com.market.sync.SyncService.getInstance().triggerOrdersSync();
                            SharedData.notifyOrderUpdated();
                            refreshOrdersTable(tbl, uid, searchFld.getText());
                        }
                    });
                });
            }

            @Override protected void updateItem(Void v, boolean e) {
                super.updateItem(v, e);
                if (e || getTableRow() == null || getTableRow().getItem() == null) {
                    setGraphic(null); return;
                }
                boolean pending = "قيد الانتظار".equals(getTableRow().getItem().status);
                editBtn.setDisable(!pending);
                deleteBtn.setDisable(!pending);
                editBtn.setOpacity(pending ? 1.0 : 0.3);
                deleteBtn.setOpacity(pending ? 1.0 : 0.3);
                setGraphic(box);
            }
        });

        tbl.getColumns().addAll(
            col("رقم الطلب",    o -> o.id),
            col("تاجر الجملة",  o -> o.wholesalerName),
            col("المنتجات",     o -> o.itemsSummary()),
            col("المبلغ",       o -> String.format("%.2f دج", o.totalAmount)),
            statusCol,
            col("التاريخ",     o -> o.date),
            actionsCol
        );

        // تعبئة أولية
        refreshOrdersTable(tbl, uid, "");

        // بحث فوري
        searchFld.textProperty().addListener((obs, old2, kw) -> refreshOrdersTable(tbl, uid, kw));

        // ── تسجيل مستمع تحديث الطلبات لهذه الصفحة ────────────
        Runnable orderListener = () -> {
            javafx.application.Platform.runLater(() ->
                refreshOrdersTable(tbl, uid, searchFld.getText()));
        };
        SharedData.addOrderUpdateListener(orderListener);

        // إلغاء التسجيل عند تبديل الصفحة (نظّف القائمة تلقائياً)
        tbl.sceneProperty().addListener((obs2, oldScene, newScene) -> {
            if (newScene == null) SharedData.removeOrderUpdateListener(orderListener);
        });

        // ── تسجيل مستمع تحديث الشحنات (يؤثر على أسعار الطلبات) ──
        Runnable shipListener = () -> {
            javafx.application.Platform.runLater(() ->
                refreshOrdersTable(tbl, uid, searchFld.getText()));
        };
        SharedData.addShipmentUpdateListener(shipListener);
        tbl.sceneProperty().addListener((obs3, oldScene, newScene) -> {
            if (newScene == null) SharedData.removeShipmentUpdateListener(shipListener);
        });

        page.getChildren().addAll(topBar, card(tbl));
        return scroll(page);
    }

    /** تعبئة/تحديث بيانات جدول الطلبات */
    private static void refreshOrdersTable(TableView<Order> tbl, String uid, String keyword) {
        tbl.getItems().clear();
        String kw = keyword == null ? "" : keyword.trim().toLowerCase();
        SharedData.orders.stream()
            .filter(o -> o.retailerId.equals(uid))
            .filter(o -> kw.isEmpty()
                || o.id.toLowerCase().contains(kw)
                || o.wholesalerName.toLowerCase().contains(kw)
                || o.status.toLowerCase().contains(kw))
            .sorted((a, b) -> b.id.compareTo(a.id))
            .forEach(tbl.getItems()::add);
    }

    /**
     * حوار تعديل الطلب — يسمح بتغيير الكميات وحذف منتجات قبل القبول.
     * الأزرار: ✅ تأكيد التعديل  |  ✕ حذف منتج  |  إلغاء
     */
    private static void showEditOrderDialog(Order order, Runnable onSave) {
        javafx.stage.Stage dialog = new javafx.stage.Stage();
        dialog.initModality(javafx.stage.Modality.APPLICATION_MODAL);
        dialog.setTitle("✏️ تعديل الطلب " + order.id);
        dialog.setMinWidth(520);
        dialog.setResizable(true);

        VBox root = new VBox(14);
        root.setPadding(new Insets(24));
        root.setStyle("-fx-background-color:" + ThemeManager.BG() + ";");
        root.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
        root.setFillWidth(true);

        // ── عنوان ─────────────────────────────────────────────
        Label titleLbl = new Label("✏️ تعديل الطلب — " + order.id);
        titleLbl.setStyle("-fx-font-size:16px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";");

        Label noteLbl = new Label("ℹ  عدّل الكميات أو احذف منتجاً من الطلب. لإضافة منتج جديد احذف الطلب وأنشئ آخر.");
        noteLbl.setStyle("-fx-text-fill:" + ThemeManager.TEXT2() + ";-fx-font-size:12px;-fx-background-color:" + ThemeManager.BG2() + ";-fx-padding:8 12;-fx-background-radius:6;");
        noteLbl.setWrapText(true);

        // ── رسالة الخطأ ────────────────────────────────────────
        Label errLbl = new Label();
        errLbl.setStyle("-fx-text-fill:#ff6b6b;-fx-font-size:12px;-fx-wrap-text:true;");
        errLbl.setWrapText(true);
        errLbl.setVisible(false);
        errLbl.setManaged(false);

        // ── قائمة منتجات الطلب (كل سطر = منتج + كمية + حذف) ──
        // نسخ عميق حتى لا يؤثر التعديل على order.items الأصلية قبل الحفظ
        List<Order.OrderItem> editableItems = new ArrayList<>();
        for (Order.OrderItem oi : order.items) {
            editableItems.add(new Order.OrderItem(oi.productId, oi.productName, oi.productType, oi.price, oi.quantity));
        }
        // حفظ الكميات الأصلية قبل أي تعديل — يُستخدم لحساب الفرق الحقيقي عند الحفظ
        java.util.Map<String, Integer> originalQty = new java.util.HashMap<>();
        for (Order.OrderItem oi : order.items) {
            originalQty.put(oi.productId, oi.quantity);
        }
        VBox itemsContainer = new VBox(8);

        // مجموع متحرك (يُحدَّث تلقائياً)
        Label totalLbl = new Label();
        totalLbl.setStyle("-fx-font-size:15px;-fx-font-weight:bold;-fx-text-fill:" + ACCENT + ";-fx-padding:8 0 0 0;");

        // دالة لإعادة رسم قائمة المنتجات
        Runnable[] rebuildItems = new Runnable[1];

        rebuildItems[0] = () -> {
            itemsContainer.getChildren().clear();

            // رأس الجدول
            HBox header2 = new HBox(8);
            header2.setPadding(new Insets(4, 12, 4, 12));
            header2.setStyle("-fx-background-color:" + ThemeManager.BG3() + ";-fx-background-radius:6;");
            Label hProd  = new Label("المنتج");       hProd.setStyle("-fx-font-size:12px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT2() + ";-fx-min-width:150;");
            Label hPrice = new Label("السعر/صندوق");  hPrice.setStyle("-fx-font-size:12px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT2() + ";-fx-min-width:100;");
            Region hSp   = new Region(); HBox.setHgrow(hSp, Priority.ALWAYS);
            Label hQty   = new Label("الكمية");       hQty.setStyle("-fx-font-size:12px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT2() + ";-fx-min-width:80;-fx-alignment:CENTER;");
            Label hDel   = new Label("حذف");          hDel.setStyle("-fx-font-size:12px;-fx-font-weight:bold;-fx-text-fill:#ff6b6b;-fx-min-width:40;-fx-alignment:CENTER;");
            header2.getChildren().addAll(hProd, hPrice, hSp, hQty, hDel);
            itemsContainer.getChildren().add(header2);

            for (Order.OrderItem oi : new ArrayList<>(editableItems)) {
                int available = SharedData.products.stream()
                    .filter(p -> p.id.equals(oi.productId))
                    .mapToInt(p -> p.availableQuantity() + oi.quantity)
                    .findFirst().orElse(oi.quantity);

                HBox row = new HBox(8);
                row.setAlignment(Pos.CENTER_RIGHT);
                row.setPadding(new Insets(8, 12, 8, 12));
                row.setStyle("-fx-background-color:" + ThemeManager.BG2() + ";-fx-background-radius:8;-fx-border-color:" + ThemeManager.BORDER() + ";-fx-border-radius:8;-fx-border-width:1;");

                Label pName = new Label(oi.productName);
                pName.setStyle("-fx-font-size:13px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";-fx-min-width:150;");
                pName.setWrapText(false);

                Label priceLbl = new Label(String.format("%.2f دج", oi.price));
                priceLbl.setStyle("-fx-font-size:12px;-fx-text-fill:" + ACCENT + ";-fx-min-width:100;");

                Region rowSp = new Region(); HBox.setHgrow(rowSp, Priority.ALWAYS);

                // +/- الكمية
                Button minusBtn = new Button("−");
                minusBtn.setStyle("-fx-background-color:" + ThemeManager.BG3() + ";-fx-text-fill:" + ThemeManager.TEXT1() + ";-fx-font-size:14px;-fx-font-weight:bold;-fx-background-radius:6;-fx-padding:2 10;-fx-cursor:hand;");
                Label qtyDisplay = new Label(String.valueOf(oi.quantity));
                qtyDisplay.setStyle("-fx-font-size:13px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";-fx-min-width:28;-fx-alignment:CENTER;");
                Button plusBtn = new Button("+");
                plusBtn.setStyle("-fx-background-color:" + ACCENT + ";-fx-text-fill:#0f1117;-fx-font-size:14px;-fx-font-weight:bold;-fx-background-radius:6;-fx-padding:2 10;-fx-cursor:hand;");

                // دالة تحديث الإجمالي المتحرك
                Runnable updateTotalNow = () -> {
                    double t = editableItems.stream().mapToDouble(x -> x.price * x.quantity).sum();
                    totalLbl.setText("💰 الإجمالي: " + String.format("%.2f دج", t));
                };

                minusBtn.setOnAction(ev -> {
                    if (oi.quantity > 1) {
                        oi.quantity--;
                        qtyDisplay.setText(String.valueOf(oi.quantity));
                        updateTotalNow.run();
                    }
                });
                plusBtn.setOnAction(ev -> {
                    if (oi.quantity < available) {
                        oi.quantity++;
                        qtyDisplay.setText(String.valueOf(oi.quantity));
                        updateTotalNow.run();
                    } else {
                        Alert w = new Alert(Alert.AlertType.WARNING);
                        w.setHeaderText("⚠ المتاح: " + available + " صندوق فقط");
                        w.showAndWait();
                    }
                });
                HBox qtyBox = new HBox(6, plusBtn, qtyDisplay, minusBtn);
                qtyBox.setAlignment(Pos.CENTER);
                qtyBox.setMinWidth(100);

                // زر حذف المنتج من الطلب
                Button delBtn = new Button("✕");
                delBtn.setStyle("-fx-background-color:#ff6b6b22;-fx-text-fill:#ff6b6b;-fx-font-size:13px;-fx-font-weight:bold;-fx-background-radius:6;-fx-padding:4 10;-fx-cursor:hand;-fx-min-width:36;");
                delBtn.setOnAction(ev -> {
                    if (editableItems.size() <= 1) {
                        errLbl.setText("⚠ لا يمكن حذف جميع المنتجات — احذف الطلب كاملاً بدلاً من ذلك.");
                        errLbl.setVisible(true); errLbl.setManaged(true);
                        return;
                    }
                    // إعادة الكمية المحجوزة للمنتج في الذاكرة فقط (الحفظ يتم عند التأكيد النهائي)
                    SharedData.products.stream()
                        .filter(p -> p.id.equals(oi.productId))
                        .findFirst()
                        .ifPresent(p -> p.reservedQuantity = Math.max(0, p.reservedQuantity - oi.quantity));
                    editableItems.remove(oi);
                    errLbl.setVisible(false); errLbl.setManaged(false);
                    rebuildItems[0].run();
                    double t = editableItems.stream().mapToDouble(x -> x.price * x.quantity).sum();
                    totalLbl.setText("💰 الإجمالي: " + String.format("%.2f دج", t));
                });

                row.getChildren().addAll(pName, priceLbl, rowSp, qtyBox, delBtn);
                itemsContainer.getChildren().add(row);
            }

            if (editableItems.isEmpty()) {
                Label emptyLbl = new Label("لا توجد منتجات — احذف الطلب كاملاً.");
                emptyLbl.setStyle("-fx-text-fill:" + ThemeManager.TEXT2() + ";-fx-font-size:13px;-fx-padding:12;");
                itemsContainer.getChildren().add(emptyLbl);
            }
        };

        rebuildItems[0].run();
        double initTotal = editableItems.stream().mapToDouble(x -> x.price * x.quantity).sum();
        totalLbl.setText("💰 الإجمالي: " + String.format("%.2f دج", initTotal));

        // ── أزرار التأكيد والإلغاء — StackPane+Label لتجاوز مشكلة RTL ──
        String confirmTxtColor = ThemeManager.isDark() ? "#0f1117" : "#ffffff";
        Label confirmLbl = new Label("حفظ التعديلات");
        confirmLbl.setStyle("-fx-font-size:14px;-fx-font-weight:bold;-fx-text-fill:" + confirmTxtColor + ";");
        confirmLbl.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
        StackPane confirmBtn = new StackPane(confirmLbl);
        confirmBtn.setPrefHeight(46);
        confirmBtn.setMaxWidth(Double.MAX_VALUE);
        String confirmBase = "-fx-background-color:" + ACCENT + ";-fx-background-radius:12;-fx-cursor:hand;-fx-effect:dropshadow(gaussian," + ACCENT + "44,10,0,0,3);";
        String confirmHover = "-fx-background-color:" + ACCENT + "dd;-fx-background-radius:12;-fx-cursor:hand;-fx-effect:dropshadow(gaussian," + ACCENT + "66,14,0,0,4);";
        confirmBtn.setStyle(confirmBase);
        confirmBtn.setOnMouseEntered(e -> confirmBtn.setStyle(confirmHover));
        confirmBtn.setOnMouseExited(e  -> confirmBtn.setStyle(confirmBase));

        Label cancelLbl = new Label("إلغاء");
        cancelLbl.setStyle("-fx-font-size:13px;-fx-font-weight:bold;-fx-text-fill:#ff6b6b;");
        cancelLbl.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
        StackPane cancelBtn = new StackPane(cancelLbl);
        cancelBtn.setPrefHeight(46);
        cancelBtn.setMaxWidth(Double.MAX_VALUE);
        String cancelBase  = "-fx-background-color:#ff6b6b18;-fx-background-radius:12;-fx-cursor:hand;-fx-border-color:#ff6b6b55;-fx-border-radius:12;-fx-border-width:1.5;";
        String cancelHover = "-fx-background-color:#ff6b6b30;-fx-background-radius:12;-fx-cursor:hand;-fx-border-color:#ff6b6b;-fx-border-radius:12;-fx-border-width:2;-fx-effect:dropshadow(gaussian,#ff6b6b44,8,0,0,2);";
        cancelBtn.setStyle(cancelBase);
        cancelBtn.setOnMouseEntered(e -> cancelBtn.setStyle(cancelHover));
        cancelBtn.setOnMouseExited(e  -> cancelBtn.setStyle(cancelBase));
        cancelBtn.setOnMouseClicked(e -> dialog.close());

        confirmBtn.setOnMouseClicked(e -> {
            errLbl.setVisible(false); errLbl.setManaged(false);
            if (editableItems.isEmpty()) {
                errLbl.setText("⚠ لا يمكن حفظ طلب بدون منتجات. احذف الطلب كاملاً.");
                errLbl.setVisible(true); errLbl.setManaged(true);
                return;
            }

            // تحديث الحجوزات: أعد حساب الفرق لكل منتج بين القديم والجديد
            // نستخدم originalQty لأن order.items لا تزال تحمل الكميات الأصلية
            for (Map.Entry<String, Integer> entry : originalQty.entrySet()) {
                String pid = entry.getKey();
                int oldQty = entry.getValue();
                int newQty = editableItems.stream()
                    .filter(x -> x.productId.equals(pid))
                    .mapToInt(x -> x.quantity).findFirst().orElse(0);
                int diff = newQty - oldQty;
                if (diff != 0) {
                    SharedData.products.stream()
                        .filter(p -> p.id.equals(pid))
                        .findFirst()
                        .ifPresent(p -> {
                            p.reservedQuantity = Math.max(0, p.reservedQuantity + diff);
                            // ✅ حفظ الكمية الجديدة في SQLite وجدولة المزامنة مع Supabase
                            com.market.sync.SyncService.getInstance().products()
                                .updateStock(p.id, p.quantity, p.reservedQuantity);
                            SupabaseSync.updateProductStock(p);
                        });
                }
            }
            // ✅ حفظ المنتجات المحذوفة من الطلب (إعادة تحرير حجزها)
            for (Map.Entry<String, Integer> entry : originalQty.entrySet()) {
                String pid = entry.getKey();
                boolean stillInOrder = editableItems.stream().anyMatch(x -> x.productId.equals(pid));
                if (!stillInOrder) {
                    int oldQty = entry.getValue();
                    SharedData.products.stream()
                        .filter(p -> p.id.equals(pid))
                        .findFirst()
                        .ifPresent(p -> {
                            p.reservedQuantity = Math.max(0, p.reservedQuantity - oldQty);
                            com.market.sync.SyncService.getInstance().products()
                                .updateStock(p.id, p.quantity, p.reservedQuantity);
                            SupabaseSync.updateProductStock(p);
                        });
                }
            }

            // تطبيق التعديلات على الطلب الأصلي
            order.items.clear();
            order.items.addAll(editableItems);
            order.calcTotal();

            // ✅ حفظ الطلب المعدَّل في SQLite وجدولة المزامنة مع Supabase
            SupabaseSync.saveOrder(order);
            com.market.sync.SyncService.getInstance().triggerOrdersSync();
            com.market.sync.SyncService.getInstance().triggerProductsSync();

            NotificationManager.addForUser(order.wholesalerId,
                "✏️ تعديل طلب",
                "عدّل " + Session.getName() + " الطلب " + order.id
                    + " — المبلغ الجديد: " + String.format("%.2f دج", order.totalAmount), "info");

            // ✅ تحديث فوري لجميع الصفحات المرتبطة (متابعة الطلبات + صفحة الجملة + المخزون)
            SharedData.notifyOrderUpdated();
            SharedData.notifyShipmentUpdated();
            SharedData.notifyDataUpdated();

            dialog.close();
            if (onSave != null) onSave.run();
        });

        HBox btnRow = new HBox(12, confirmBtn, cancelBtn);
        HBox.setHgrow(confirmBtn, Priority.ALWAYS);
        HBox.setHgrow(cancelBtn, Priority.ALWAYS);
        btnRow.setPadding(new Insets(4, 0, 0, 0));

        ScrollPane scrollItems = new ScrollPane(itemsContainer);
        scrollItems.setFitToWidth(true);
        scrollItems.setStyle("-fx-background-color:transparent;-fx-background:transparent;");
        scrollItems.setMaxHeight(360);
        VBox.setVgrow(scrollItems, Priority.ALWAYS);

        // ── معلومات تاجر الجملة ────────────────────────────────
        String wPhoneEdit = UserAccount.DB.stream()
            .filter(u -> u.username.equals(order.wholesalerId))
            .findFirst().map(u -> u.phone != null ? u.phone : "").orElse("");
        // BorderPane يمتد دائماً بعرض الـ VBox الأب — الحل الأضمن لـ RTL
        BorderPane wholesalerBar = new BorderPane();
        wholesalerBar.setPadding(new Insets(10, 14, 10, 14));
        wholesalerBar.setStyle("-fx-background-color:" + ThemeManager.BG2() + ";-fx-background-radius:10;-fx-border-color:" + ThemeManager.BORDER() + ";-fx-border-radius:10;-fx-border-width:1;");

        Label wNameLbl = new Label("🏪  " + order.wholesalerName);
        wNameLbl.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
        wNameLbl.setStyle("-fx-font-size:13px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";-fx-background-color:" + ThemeManager.BG3() + ";-fx-padding:3 10;-fx-background-radius:20;");
        wholesalerBar.setRight(wNameLbl);
        BorderPane.setAlignment(wNameLbl, Pos.CENTER_RIGHT);

        if (!wPhoneEdit.isEmpty()) {
            Label wPhoneLbl = new Label("📞  " + wPhoneEdit);
            wPhoneLbl.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
            wPhoneLbl.setStyle("-fx-font-size:13px;-fx-font-weight:bold;-fx-text-fill:#00e5a0;-fx-background-color:#00e5a018;-fx-padding:3 10;-fx-background-radius:20;");
            wholesalerBar.setLeft(wPhoneLbl);
            BorderPane.setAlignment(wPhoneLbl, Pos.CENTER_LEFT);
        }

        root.getChildren().addAll(titleLbl, wholesalerBar, noteLbl, new Separator(), scrollItems, totalLbl, errLbl, new Separator(), btnRow);

        double height = Math.min(650, 280 + order.items.size() * 70);
        dialog.setScene(new Scene(root, 540, height));
        dialog.show();
    }

}