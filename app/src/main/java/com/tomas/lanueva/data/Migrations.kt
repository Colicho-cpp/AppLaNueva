package com.tomas.lanueva.data

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

// De qué producto viejo sale el precio y la forma de venta de su categoría: el del precio más reciente.
private const val REFERENCE_PRODUCT =
    "(SELECT p.id FROM products p JOIN product_prices pp ON pp.productId = p.id " +
        "WHERE p.categoryId = c.id ORDER BY p.archived, pp.validFrom DESC, pp.id DESC LIMIT 1)"

/**
 * 1 → 2: se da vuelta el catálogo. Las categorías pasan a ser los productos (con precio y forma de
 * venta) y los productos viejos pasan a ser sus tipos. Se arma todo en tablas nuevas con los datos
 * copiados y recién al final se reemplazan las viejas.
 */
internal val MIGRATION_1_2_SQL = listOf(
    "CREATE TABLE `products_new` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, " +
        "`unitType` TEXT NOT NULL, `photo` TEXT, `createdAt` INTEGER NOT NULL, `archived` INTEGER NOT NULL)",
    "INSERT INTO products_new (id, name, unitType, photo, createdAt, archived) " +
        "SELECT c.id, c.name, COALESCE((SELECT r.unitType FROM products r WHERE r.id = $REFERENCE_PRODUCT), 'UNIT'), " +
        "c.photo, c.createdAt, c.archived FROM categories c",

    "CREATE TABLE `product_prices_new` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `productId` INTEGER NOT NULL, " +
        "`price` INTEGER NOT NULL, `validFrom` INTEGER NOT NULL, FOREIGN KEY(`productId`) REFERENCES `products`(`id`) " +
        "ON UPDATE NO ACTION ON DELETE CASCADE )",
    "INSERT INTO product_prices_new (id, productId, price, validFrom) " +
        "SELECT h.id, c.id, h.price, h.validFrom FROM categories c " +
        "JOIN product_prices h ON h.productId = $REFERENCE_PRODUCT",

    "CREATE TABLE `product_types` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `productId` INTEGER NOT NULL, " +
        "`name` TEXT NOT NULL, `photo` TEXT, `createdAt` INTEGER NOT NULL, `archived` INTEGER NOT NULL, " +
        "FOREIGN KEY(`productId`) REFERENCES `products`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT )",
    "INSERT INTO product_types (id, productId, name, photo, createdAt, archived) " +
        "SELECT id, categoryId, name, photo, createdAt, archived FROM products",

    "CREATE TABLE `sale_items_new` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `saleId` INTEGER NOT NULL, " +
        "`productId` INTEGER, `productName` TEXT NOT NULL, `typeId` INTEGER, `typeName` TEXT, `unitType` TEXT NOT NULL, " +
        "`quantity` INTEGER NOT NULL, `unitPrice` INTEGER NOT NULL, `lineTotal` INTEGER NOT NULL, " +
        "FOREIGN KEY(`saleId`) REFERENCES `sales`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , " +
        "FOREIGN KEY(`productId`) REFERENCES `products`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL , " +
        "FOREIGN KEY(`typeId`) REFERENCES `product_types`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL )",
    "INSERT INTO sale_items_new (id, saleId, productId, productName, typeId, typeName, unitType, quantity, unitPrice, lineTotal) " +
        "SELECT i.id, i.saleId, c.id, COALESCE(c.name, i.productName), p.id, " +
        "CASE WHEN p.id IS NULL THEN NULL ELSE i.productName END, i.unitType, i.quantity, i.unitPrice, i.lineTotal " +
        "FROM sale_items i LEFT JOIN products p ON p.id = i.productId LEFT JOIN categories c ON c.id = p.categoryId",

    "DROP TABLE sale_items",
    "DROP TABLE product_prices",
    "DROP TABLE products",
    "DROP TABLE categories",
    "ALTER TABLE products_new RENAME TO products",
    "ALTER TABLE product_prices_new RENAME TO product_prices",
    "ALTER TABLE sale_items_new RENAME TO sale_items",
    "CREATE INDEX `index_product_prices_productId` ON `product_prices` (`productId`)",
    "CREATE INDEX `index_product_types_productId` ON `product_types` (`productId`)",
    "CREATE INDEX `index_sale_items_saleId` ON `sale_items` (`saleId`)",
    "CREATE INDEX `index_sale_items_productId` ON `sale_items` (`productId`)",
    "CREATE INDEX `index_sale_items_typeId` ON `sale_items` (`typeId`)",
)

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) = MIGRATION_1_2_SQL.forEach(db::execSQL)
}
