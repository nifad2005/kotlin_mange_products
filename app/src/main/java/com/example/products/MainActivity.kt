package com.example.products

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.io.File
import java.util.UUID

// Data Model
data class Product(
    val id: String = UUID.randomUUID().toString(),
    var name: String,
    var description: String,
    var imageUrl: String, // Placeholder for image path/URL
    var isAvailable: Boolean
)

// --- Local Storage (Simplified CSV-like format) ---
private const val FILENAME = "products.txt"
private const val FIELD_SEPARATOR = ";;;"

fun saveProductsToFile(context: Context, products: List<Product>) {
    val file = File(context.filesDir, FILENAME)
    file.bufferedWriter().use { writer ->
        products.forEach { product ->
            writer.write("${product.id}$FIELD_SEPARATOR${product.name}$FIELD_SEPARATOR${product.description}$FIELD_SEPARATOR${product.imageUrl}$FIELD_SEPARATOR${product.isAvailable}\n")
        }
    }
}

fun loadProductsFromFile(context: Context): SnapshotStateList<Product> {
    val file = File(context.filesDir, FILENAME)
    val products = mutableStateListOf<Product>()
    if (!file.exists()) {
        return products
    }
    file.bufferedReader().useLines { lines ->
        lines.forEach { line ->
            val parts = line.split(FIELD_SEPARATOR)
            if (parts.size == 5) {
                try {
                    products.add(
                        Product(
                            id = parts[0],
                            name = parts[1],
                            description = parts[2],
                            imageUrl = parts[3],
                            isAvailable = parts[4].toBooleanStrictOrNull() ?: false
                        )
                    )
                } catch (e: Exception) {
                    println("Error parsing product line: $line \nError: ${e.message}")
                }
            }
        }
    }
    return products
}
// --- End Local Storage ---

enum class ProductScreen {
    ProductList,
    AddEditProduct
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ProductsTheme {
                ProductAppManager()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductAppManager() {
    val context = LocalContext.current
    var allProducts by remember { mutableStateOf(loadProductsFromFile(context)) }
    var currentScreen by remember { mutableStateOf(ProductScreen.ProductList) }
    var productToEdit by remember { mutableStateOf<Product?>(null) }

    LaunchedEffect(allProducts.toList()) {
        saveProductsToFile(context, allProducts)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        when (currentScreen) {
                            ProductScreen.ProductList -> "Products"
                            ProductScreen.AddEditProduct -> if (productToEdit == null) "Add New Product" else "Edit Product"
                        }
                    )
                },
                navigationIcon = {
                    if (currentScreen == ProductScreen.AddEditProduct) {
                        IconButton(onClick = {
                            currentScreen = ProductScreen.ProductList
                            productToEdit = null
                        }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            if (currentScreen == ProductScreen.ProductList) {
                FloatingActionButton(onClick = {
                    productToEdit = null
                    currentScreen = ProductScreen.AddEditProduct
                }) {
                    Icon(Icons.Filled.Add, contentDescription = "Add Product")
                }
            }
        }
    ) { paddingValues ->
        Box(modifier = Modifier.padding(paddingValues)) {
            when (currentScreen) {
                ProductScreen.ProductList -> ProductListScreen(
                    allProducts = allProducts,
                    onToggleAvailability = { product ->
                        val index = allProducts.indexOfFirst { it.id == product.id }
                        if (index != -1) {
                            allProducts[index] = product.copy(isAvailable = !product.isAvailable)
                        }
                    },
                    onEditProduct = { product ->
                        productToEdit = product
                        currentScreen = ProductScreen.AddEditProduct
                    }
                )
                ProductScreen.AddEditProduct -> AddEditProductScreen(
                    product = productToEdit,
                    onSaveProduct = { product ->
                        if (productToEdit == null) {
                            allProducts.add(product)
                        } else {
                            val index = allProducts.indexOfFirst { it.id == product.id }
                            if (index != -1) {
                                allProducts[index] = product
                            }
                        }
                        currentScreen = ProductScreen.ProductList
                        productToEdit = null
                    },
                    onCancel = {
                        currentScreen = ProductScreen.ProductList
                        productToEdit = null
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductListScreen(
    allProducts: List<Product>,
    onToggleAvailability: (Product) -> Unit,
    onEditProduct: (Product) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(1) } // Default to "Available Products"
    val tabs = listOf("All Products", "Available Products")

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = selectedTab) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    text = { Text(title) }
                )
            }
        }

        val productsToShow = when (selectedTab) {
            0 -> allProducts
            1 -> allProducts.filter { it.isAvailable }
            else -> emptyList()
        }

        if (productsToShow.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    when (selectedTab) {
                        0 -> "No products have been added yet."
                        1 -> "No products are currently available."
                        else -> "No products to display."
                    }
                )
            }
        } else {
            LazyColumn(modifier = Modifier.padding(8.dp)) {
                items(productsToShow, key = { it.id }) { product ->
                    ProductItem(
                        product = product,
                        onToggleAvailability = { onToggleAvailability(product) },
                        onEdit = { onEditProduct(product) }
                    )
                    HorizontalDivider()
                }
            }
        }
    }
}

@Composable
fun ProductItem(product: Product, onToggleAvailability: () -> Unit, onEdit: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .clickable(onClick = onEdit),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(product.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                Text(product.description, style = MaterialTheme.typography.bodyMedium, maxLines = 2)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (product.isAvailable) "Available" else "Unavailable",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (product.isAvailable) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.Medium
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text("Image: ${product.imageUrl}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
            }
            Spacer(modifier = Modifier.width(16.dp))
            Switch(
                checked = product.isAvailable,
                onCheckedChange = { onToggleAvailability() }
            )
        }
    }
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditProductScreen(
    product: Product?,
    onSaveProduct: (Product) -> Unit,
    onCancel: () -> Unit
) {
    var name by remember(product) { mutableStateOf(product?.name ?: "") }
    var description by remember(product) { mutableStateOf(product?.description ?: "") }
    var imageUrl by remember(product) { mutableStateOf(product?.imageUrl ?: "") }
    var isAvailable by remember(product) { mutableStateOf(product?.isAvailable ?: true) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(if (product == null) "Add New Product" else "Edit Product", style = MaterialTheme.typography.headlineSmall)

        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Product Name") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        OutlinedTextField(
            value = description,
            onValueChange = { description = it },
            label = { Text("Description (max 2 lines)") },
            modifier = Modifier.fillMaxWidth(),
            minLines = 2,
            maxLines = 2
        )
        OutlinedTextField(
            value = imageUrl,
            onValueChange = { imageUrl = it },
            label = { Text("Image URL/Path") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text("Available: ")
            Spacer(modifier = Modifier.weight(1f)) // Push switch to the end
            Switch(checked = isAvailable, onCheckedChange = { isAvailable = it })
        }

        Spacer(modifier = Modifier.weight(1f)) // Push buttons to the bottom

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onCancel) {
                Text("Cancel")
            }
            Spacer(modifier = Modifier.width(8.dp))
            FilledTonalButton(onClick = { // Changed to FilledTonalButton
                val newOrUpdatedProduct = product?.copy(
                    name = name,
                    description = description,
                    imageUrl = imageUrl,
                    isAvailable = isAvailable
                ) ?: Product(
                    name = name,
                    description = description,
                    imageUrl = imageUrl,
                    isAvailable = isAvailable
                )
                if (name.isNotBlank() && description.isNotBlank()) {
                    onSaveProduct(newOrUpdatedProduct)
                }
            }) {
                Text("Save Product")
            }
        }
    }
}

@Composable
fun ProductsTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(),
        typography = androidx.compose.material3.Typography(),
        content = content
    )
}
