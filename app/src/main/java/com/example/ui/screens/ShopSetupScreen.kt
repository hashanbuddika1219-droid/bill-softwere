package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AddBusiness
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.BusinessType
import com.example.data.Shop
import com.example.localization.AppLanguage
import com.example.localization.LocalAppStrings
import com.example.ui.components.CleanCard
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.StatusPill
import com.example.ui.theme.BrandTeal
import com.example.ui.theme.BrandTealContainer
import com.example.ui.theme.InkSecondary

@Composable
fun ShopSetupScreen(
    shops: List<Shop>,
    language: AppLanguage,
    userEmail: String,
    onLanguageChange: (AppLanguage) -> Unit,
    onSelectShop: (String) -> Unit,
    onCreateShop: (name: String, type: BusinessType, address: String, phone: String, currency: String) -> Unit,
    onRefresh: () -> Unit = {},
    onSignOut: () -> Unit
) {
    val strings = LocalAppStrings.current
    var showCreateDialog by remember { mutableStateOf(false) }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(strings.setupShopTitle, style = MaterialTheme.typography.headlineMedium)
                        Text(userEmail, style = MaterialTheme.typography.bodyMedium, color = InkSecondary)
                    }
                    Row {
                        IconButton(onClick = onRefresh, modifier = Modifier.testTag("setup_refresh_button")) {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh shops")
                        }
                        IconButton(onClick = onSignOut, modifier = Modifier.testTag("setup_sign_out_button")) {
                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = strings.signOut)
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppLanguage.entries.forEach { lang ->
                        FilterChip(
                            selected = language == lang,
                            onClick = { onLanguageChange(lang) },
                            label = { Text(lang.displayLabel) }
                        )
                    }
                }

                Spacer(Modifier.height(18.dp))

                Button(
                    onClick = { showCreateDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("register_new_shop_button")
                ) {
                    Icon(Icons.Default.AddBusiness, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(strings.createShop)
                }

                Spacer(Modifier.height(20.dp))
                Text(strings.yourShops, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(10.dp))

                if (shops.isEmpty()) {
                    EmptyStatePanel(
                        icon = Icons.Default.Storefront,
                        title = "No shop registered yet",
                        subtitle = "Create your first supermarket, grocery, hardware, mobile, clothing, or pharmacy store."
                    )
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(shops, key = { it.id }) { shop ->
                            CleanCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("shop_card_${shop.id}"),
                                onClick = { onSelectShop(shop.id) }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(shop.name, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            "${BusinessType.safeValueOf(shop.businessType).label} • ${shop.currency}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = InkSecondary
                                        )
                                        if (shop.address.isNotBlank()) {
                                            Text(shop.address, style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                                        }
                                    }
                                    StatusPill(
                                        text = shop.subscriptionStatus,
                                        textColor = BrandTeal,
                                        backgroundColor = BrandTealContainer
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateShopDialog(
            onDismiss = { showCreateDialog = false },
            onSave = { name, type, addr, phone, cur ->
                showCreateDialog = false
                onCreateShop(name, type, addr, phone, cur)
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateShopDialog(
    onDismiss: () -> Unit,
    onSave: (String, BusinessType, String, String, String) -> Unit
) {
    val strings = LocalAppStrings.current
    var name by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var currency by remember { mutableStateOf("LKR") }
    var selectedType by remember { mutableStateOf(BusinessType.GROCERY) }
    var expanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(dismissOnClickOutside = false),
        title = { Text(strings.createShop) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(strings.shopName) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("new_shop_name_input")
                )
                ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
                    OutlinedTextField(
                        value = selectedType.label,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(strings.businessType) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        BusinessType.entries.forEach { bt ->
                            DropdownMenuItem(
                                text = { Text(bt.label) },
                                onClick = {
                                    selectedType = bt
                                    expanded = false
                                }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text(strings.address) },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text(strings.phone) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = currency,
                    onValueChange = { currency = it.uppercase().take(6) },
                    label = { Text(strings.currency) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (name.isNotBlank()) onSave(name, selectedType, address, phone, currency) },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("confirm_create_shop_button")
            ) {
                Text(strings.save)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}
