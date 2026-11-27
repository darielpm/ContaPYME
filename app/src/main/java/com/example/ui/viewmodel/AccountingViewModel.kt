package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppDatabase
import com.example.data.model.AccountingPeriodType
import com.example.data.model.AccountingSummary
import com.example.data.model.Product
import com.example.data.model.Sale
import com.example.data.model.SaleWithItems
import com.example.data.repository.AccountingRepository
import com.example.data.repository.AccountingRepository.CartItem
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class MainTab {
    POS,
    CONTABILIDAD,
    INVENTARIO,
    AJUSTES
}

enum class ScannerTarget {
    POS_CART,
    PRODUCT_REGISTRATION
}

class AccountingViewModel(application: Application) : AndroidViewModel(application) {

    private val database = AppDatabase.getInstance(application)
    val repository = AccountingRepository(database)

    // --- Activation ---
    private val _isActivated = MutableStateFlow<Boolean?>(null)
    val isActivated: StateFlow<Boolean?> = _isActivated.asStateFlow()

    private val _activationError = MutableStateFlow<String?>(null)
    val activationError: StateFlow<String?> = _activationError.asStateFlow()

    // --- Navigation & UI ---
    private val _currentTab = MutableStateFlow(MainTab.POS)
    val currentTab: StateFlow<MainTab> = _currentTab.asStateFlow()

    private val _uiMessage = MutableSharedFlow<String>()
    val uiMessage: SharedFlow<String> = _uiMessage.asSharedFlow()

    // --- Scanner State ---
    private val _isScannerOpen = MutableStateFlow(false)
    val isScannerOpen: StateFlow<Boolean> = _isScannerOpen.asStateFlow()

    private val _scannerTarget = MutableStateFlow(ScannerTarget.POS_CART)
    val scannerTarget: StateFlow<ScannerTarget> = _scannerTarget.asStateFlow()

    private val _scannedBarcodeForNewProduct = MutableStateFlow<String?>(null)
    val scannedBarcodeForNewProduct: StateFlow<String?> = _scannedBarcodeForNewProduct.asStateFlow()

    // --- POS & Cart ---
    private val _cartItems = MutableStateFlow<List<CartItem>>(emptyList())
    val cartItems: StateFlow<List<CartItem>> = _cartItems.asStateFlow()

    private val _paymentMethod = MutableStateFlow("Efectivo")
    val paymentMethod: StateFlow<String> = _paymentMethod.asStateFlow()

    private val _cashReceived = MutableStateFlow("")
    val cashReceived: StateFlow<String> = _cashReceived.asStateFlow()

    private val _customerName = MutableStateFlow("")
    val customerName: StateFlow<String> = _customerName.asStateFlow()

    private val _saleNotes = MutableStateFlow("")
    val saleNotes: StateFlow<String> = _saleNotes.asStateFlow()

    private val _lastCompletedSale = MutableStateFlow<SaleWithItems?>(null)
    val lastCompletedSale: StateFlow<SaleWithItems?> = _lastCompletedSale.asStateFlow()

    private val _showSaleSuccessDialog = MutableStateFlow(false)
    val showSaleSuccessDialog: StateFlow<Boolean> = _showSaleSuccessDialog.asStateFlow()

    // --- Accounting ---
    private val _selectedAccountingPeriod = MutableStateFlow(AccountingPeriodType.DIARIO)
    val selectedAccountingPeriod: StateFlow<AccountingPeriodType> = _selectedAccountingPeriod.asStateFlow()

    private val _accountingSummary = MutableStateFlow<AccountingSummary?>(null)
    val accountingSummary: StateFlow<AccountingSummary?> = _accountingSummary.asStateFlow()

    private val _isLoadingAccounting = MutableStateFlow(false)
    val isLoadingAccounting: StateFlow<Boolean> = _isLoadingAccounting.asStateFlow()

    // --- Products & Inventory ---
    private val _productSearchQuery = MutableStateFlow("")
    val productSearchQuery: StateFlow<String> = _productSearchQuery.asStateFlow()

    val products: StateFlow<List<Product>> = _productSearchQuery
        .combine(repository.getAllProducts()) { query, list ->
            if (query.isBlank()) {
                list
            } else {
                list.filter {
                    it.name.contains(query, ignoreCase = true) ||
                    it.barcode.contains(query, ignoreCase = true) ||
                    it.category.contains(query, ignoreCase = true)
                }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // --- Settings ---
    private val _businessName = MutableStateFlow("MiPyME Comercial")
    val businessName: StateFlow<String> = _businessName.asStateFlow()

    private val _currencySymbol = MutableStateFlow("$")
    val currencySymbol: StateFlow<String> = _currencySymbol.asStateFlow()

    private val _receiptFooter = MutableStateFlow("¡Gracias por su compra!")
    val receiptFooter: StateFlow<String> = _receiptFooter.asStateFlow()

    init {
        checkActivation()
        loadSettings()
    }

    fun checkActivation() {
        viewModelScope.launch {
            val activated = repository.isSystemActivated()
            _isActivated.value = activated
            if (activated) {
                loadAccounting(AccountingPeriodType.DIARIO)
                loadSettings()
            }
        }
    }

    fun activateSystem(password: String) {
        viewModelScope.launch {
            _activationError.value = null
            val success = repository.verifyAndActivate(password)
            if (success) {
                _isActivated.value = true
                _uiMessage.emit("¡Sistema MiPyME activado exitosamente!")
                loadAccounting(AccountingPeriodType.DIARIO)
                loadSettings()
            } else {
                _activationError.value = "Contraseña de activación incorrecta. Verifique e intente nuevamente."
            }
        }
    }

    fun loadSettings() {
        viewModelScope.launch {
            _businessName.value = repository.getBusinessName()
            _currencySymbol.value = repository.getCurrencySymbol()
            _receiptFooter.value = repository.getReceiptFooter()
        }
    }

    fun saveSettings(businessName: String, currencySymbol: String, receiptFooter: String) {
        viewModelScope.launch {
            repository.setBusinessName(businessName)
            repository.setCurrencySymbol(currencySymbol)
            repository.setReceiptFooter(receiptFooter)
            _businessName.value = businessName
            _currencySymbol.value = currencySymbol
            _receiptFooter.value = receiptFooter
            _uiMessage.emit("Configuración actualizada correctamente")
        }
    }

    fun setTab(tab: MainTab) {
        _currentTab.value = tab
        if (tab == MainTab.CONTABILIDAD) {
            loadAccounting(_selectedAccountingPeriod.value)
        }
    }

    // --- POS Operations ---
    fun openScanner(target: ScannerTarget) {
        _scannerTarget.value = target
        _isScannerOpen.value = true
    }

    fun closeScanner() {
        _isScannerOpen.value = false
    }

    fun onBarcodeDetected(barcode: String) {
        _isScannerOpen.value = false
        when (_scannerTarget.value) {
            ScannerTarget.POS_CART -> {
                handleBarcodeForCart(barcode)
            }
            ScannerTarget.PRODUCT_REGISTRATION -> {
                _scannedBarcodeForNewProduct.value = barcode
            }
        }
    }

    fun clearScannedBarcodeForProduct() {
        _scannedBarcodeForNewProduct.value = null
    }

    fun handleBarcodeForCart(barcode: String) {
        viewModelScope.launch {
            val product = repository.getProductByBarcode(barcode)
            if (product != null) {
                addProductToCart(product)
                _uiMessage.emit("Agregado: ${product.name}")
            } else {
                _uiMessage.emit("Código no registrado: $barcode. Puede agregarlo en Inventario.")
            }
        }
    }

    fun addProductToCart(product: Product) {
        val currentList = _cartItems.value.toMutableList()
        val index = currentList.indexOfFirst { it.product.id == product.id }
        if (index >= 0) {
            val existing = currentList[index]
            currentList[index] = existing.copy(quantity = existing.quantity + 1)
        } else {
            currentList.add(CartItem(product = product, quantity = 1))
        }
        _cartItems.value = currentList
    }

    fun updateCartItemQuantity(productId: Long, delta: Int) {
        val currentList = _cartItems.value.toMutableList()
        val index = currentList.indexOfFirst { it.product.id == productId }
        if (index >= 0) {
            val existing = currentList[index]
            val newQty = existing.quantity + delta
            if (newQty <= 0) {
                currentList.removeAt(index)
            } else {
                currentList[index] = existing.copy(quantity = newQty)
            }
            _cartItems.value = currentList
        }
    }

    fun removeFromCart(productId: Long) {
        _cartItems.value = _cartItems.value.filter { it.product.id != productId }
    }

    fun clearCart() {
        _cartItems.value = emptyList()
        _cashReceived.value = ""
        _customerName.value = ""
        _saleNotes.value = ""
    }

    fun setPaymentMethod(method: String) {
        _paymentMethod.value = method
    }

    fun setCashReceived(amountStr: String) {
        _cashReceived.value = amountStr
    }

    fun setCustomerName(name: String) {
        _customerName.value = name
    }

    fun setSaleNotes(notes: String) {
        _saleNotes.value = notes
    }

    fun processCheckout() {
        val items = _cartItems.value
        if (items.isEmpty()) return

        viewModelScope.launch {
            try {
                val completedSale = repository.checkoutSale(
                    cartItems = items,
                    paymentMethod = _paymentMethod.value,
                    customerName = _customerName.value,
                    notes = _saleNotes.value
                )
                _lastCompletedSale.value = completedSale
                _showSaleSuccessDialog.value = true
                clearCart()
                // Refresh real-time accounting
                loadAccounting(_selectedAccountingPeriod.value)
                _uiMessage.emit("¡Venta registrada con éxito!")
            } catch (e: Exception) {
                _uiMessage.emit("Error al registrar venta: ${e.message}")
            }
        }
    }

    fun dismissSaleSuccessDialog() {
        _showSaleSuccessDialog.value = false
    }

    // --- Accounting Operations ---
    fun setAccountingPeriod(period: AccountingPeriodType) {
        _selectedAccountingPeriod.value = period
        loadAccounting(period)
    }

    fun loadAccounting(period: AccountingPeriodType = _selectedAccountingPeriod.value) {
        viewModelScope.launch {
            _isLoadingAccounting.value = true
            try {
                val summary = repository.getAccountingSummary(period)
                _accountingSummary.value = summary
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                _isLoadingAccounting.value = false
            }
        }
    }

    // --- Products Operations ---
    fun setSearchQuery(query: String) {
        _productSearchQuery.value = query
    }

    fun saveProduct(
        id: Long,
        barcode: String,
        name: String,
        category: String,
        costPrice: Double,
        salePrice: Double,
        stock: Int,
        unit: String
    ) {
        viewModelScope.launch {
            try {
                val product = Product(
                    id = id,
                    barcode = barcode.trim(),
                    name = name.trim(),
                    category = category.trim().ifBlank { "General" },
                    costPrice = costPrice,
                    salePrice = salePrice,
                    stock = stock,
                    unit = unit.trim().ifBlank { "und" }
                )
                repository.saveProduct(product)
                _uiMessage.emit("Producto guardado exitosamente")
            } catch (e: Exception) {
                _uiMessage.emit("Error al guardar producto: ${e.message}")
            }
        }
    }

    fun deleteProduct(product: Product) {
        viewModelScope.launch {
            try {
                repository.deleteProduct(product)
                _uiMessage.emit("Producto eliminado")
            } catch (e: Exception) {
                _uiMessage.emit("Error al eliminar: ${e.message}")
            }
        }
    }

    fun addStock(product: Product, quantity: Int) {
        viewModelScope.launch {
            repository.adjustStock(product.id, quantity)
            _uiMessage.emit("Stock actualizado (+${quantity})")
        }
    }
}
