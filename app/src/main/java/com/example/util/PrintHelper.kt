package com.example.util

import android.content.Context
import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.WebView
import android.webkit.WebViewClient
import com.example.data.model.AccountingSummary
import com.example.data.model.SaleWithItems
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PrintHelper {

    fun printSaleReceipt(
        context: Context,
        saleWithItems: SaleWithItems,
        businessName: String,
        currency: String = "$",
        footerText: String = "¡Gracias por su preferencia!"
    ) {
        val sale = saleWithItems.sale
        val items = saleWithItems.items
        val dateFormat = SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale("es", "ES"))
        val dateStr = dateFormat.format(Date(sale.timestamp))

        val itemsHtml = StringBuilder()
        for (item in items) {
            val itemTotal = String.format(Locale.US, "%.2f", item.subtotal)
            val unitPrice = String.format(Locale.US, "%.2f", item.unitPrice)
            itemsHtml.append(
                """
                <tr>
                    <td style="padding: 4px 0; font-size: 13px;">
                        <strong>${item.productName}</strong><br/>
                        <span style="font-size: 11px; color: #555;">${item.quantity} x $currency$unitPrice (${item.productBarcode})</span>
                    </td>
                    <td style="text-align: right; vertical-align: top; padding: 4px 0; font-size: 13px; font-weight: bold;">
                        $currency$itemTotal
                    </td>
                </tr>
                """.trimIndent()
            )
        }

        val totalStr = String.format(Locale.US, "%.2f", sale.totalAmount)
        val profitStr = String.format(Locale.US, "%.2f", sale.profit)

        val customerSection = if (!sale.customerName.isNullOrBlank()) {
            "<p style='margin: 4px 0; font-size: 12px;'><strong>Cliente:</strong> ${sale.customerName}</p>"
        } else ""

        val notesSection = if (!sale.notes.isNullOrBlank()) {
            "<p style='margin: 4px 0; font-size: 12px; font-style: italic;'><strong>Notas:</strong> ${sale.notes}</p>"
        } else ""

        val html = """
        <!DOCTYPE html>
        <html>
        <head>
            <meta charset="utf-8">
            <style>
                @page { margin: 6mm; size: auto; }
                body {
                    font-family: 'Courier New', Courier, monospace, sans-serif;
                    margin: 0;
                    padding: 8px;
                    color: #000;
                    background: #fff;
                    font-size: 13px;
                    line-height: 1.3;
                    max-width: 380px;
                    margin: 0 auto;
                }
                .header { text-align: center; margin-bottom: 12px; }
                .title { font-size: 18px; font-weight: bold; margin: 0; }
                .subtitle { font-size: 12px; margin: 3px 0; color: #444; }
                .divider { border-top: 1px dashed #000; margin: 8px 0; }
                .double-divider { border-top: 2px solid #000; margin: 10px 0; }
                table { width: 100%; border-collapse: collapse; }
                .totals { margin-top: 8px; }
                .total-row { display: flex; justify-content: space-between; font-size: 15px; font-weight: bold; margin-top: 6px; }
                .footer { text-align: center; margin-top: 16px; font-size: 11px; }
            </style>
        </head>
        <body>
            <div class="header">
                <div class="title">${businessName}</div>
                <div class="subtitle">COMPROBANTE DE VENTA</div>
                <div class="subtitle">Ticket N°: <strong>${sale.saleNumber}</strong></div>
                <div class="subtitle">Fecha: ${dateStr}</div>
                ${customerSection}
                ${notesSection}
            </div>

            <div class="divider"></div>

            <table>
                <tbody>
                    $itemsHtml
                </tbody>
            </table>

            <div class="divider"></div>

            <div class="totals">
                <div style="display: flex; justify-content: space-between; font-size: 13px;">
                    <span>Forma de Pago:</span>
                    <span><strong>${sale.paymentMethod}</strong></span>
                </div>
                <div class="double-divider"></div>
                <div class="total-row">
                    <span>TOTAL A PAGAR:</span>
                    <span>$currency$totalStr</span>
                </div>
            </div>

            <div class="footer">
                <p style="margin: 4px 0;">${footerText}</p>
                <p style="margin: 4px 0; font-size: 10px; color: #666;">Sistema ContaPyME • Impreso en tiempo real</p>
            </div>
        </body>
        </html>
        """.trimIndent()

        printHtml(context, "Ticket_${sale.saleNumber}", html)
    }

    fun printAccountingReport(
        context: Context,
        summary: AccountingSummary,
        businessName: String,
        currency: String = "$"
    ) {
        val dateFormat = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("es", "ES"))
        val generatedAt = dateFormat.format(Date())

        val totalRev = String.format(Locale.US, "%.2f", summary.totalRevenue)
        val totalCost = String.format(Locale.US, "%.2f", summary.totalCost)
        val netProfit = String.format(Locale.US, "%.2f", summary.netProfit)
        val margin = String.format(Locale.US, "%.1f", summary.marginPercent)
        val avgTicket = String.format(Locale.US, "%.2f", summary.averageTicket)

        // Payment breakdown rows
        val paymentRows = StringBuilder()
        for ((method, amount) in summary.paymentBreakdown) {
            val amtStr = String.format(Locale.US, "%.2f", amount)
            val pct = if (summary.totalRevenue > 0) (amount / summary.totalRevenue) * 100.0 else 0.0
            val pctStr = String.format(Locale.US, "%.1f", pct)
            paymentRows.append(
                """
                <tr>
                    <td style="padding: 6px 8px; border-bottom: 1px solid #e2e8f0;">$method</td>
                    <td style="padding: 6px 8px; border-bottom: 1px solid #e2e8f0; text-align: right; font-weight: bold;">$currency$amtStr</td>
                    <td style="padding: 6px 8px; border-bottom: 1px solid #e2e8f0; text-align: right; color: #64748b;">$pctStr%</td>
                </tr>
                """.trimIndent()
            )
        }

        // Top products rows
        val productRows = StringBuilder()
        for ((idx, prod) in summary.topProducts.take(8).withIndex()) {
            val revStr = String.format(Locale.US, "%.2f", prod.revenue)
            val profStr = String.format(Locale.US, "%.2f", prod.profit)
            productRows.append(
                """
                <tr>
                    <td style="padding: 6px 8px; border-bottom: 1px solid #e2e8f0;">${idx + 1}. ${prod.productName}</td>
                    <td style="padding: 6px 8px; border-bottom: 1px solid #e2e8f0; text-align: center;">${prod.quantitySold}</td>
                    <td style="padding: 6px 8px; border-bottom: 1px solid #e2e8f0; text-align: right;">$currency$revStr</td>
                    <td style="padding: 6px 8px; border-bottom: 1px solid #e2e8f0; text-align: right; font-weight: bold; color: #047857;">$currency$profStr</td>
                </tr>
                """.trimIndent()
            )
        }

        // Sales transactions list
        val salesRows = StringBuilder()
        val timeFormat = SimpleDateFormat("HH:mm", Locale("es", "ES"))
        for (sale in summary.salesList.take(25)) {
            val amtStr = String.format(Locale.US, "%.2f", sale.totalAmount)
            val profStr = String.format(Locale.US, "%.2f", sale.profit)
            val timeStr = timeFormat.format(Date(sale.timestamp))
            salesRows.append(
                """
                <tr>
                    <td style="padding: 4px 6px; font-size: 11px; border-bottom: 1px solid #f1f5f9;">${sale.saleNumber}</td>
                    <td style="padding: 4px 6px; font-size: 11px; border-bottom: 1px solid #f1f5f9;">$timeStr</td>
                    <td style="padding: 4px 6px; font-size: 11px; border-bottom: 1px solid #f1f5f9;">${sale.paymentMethod}</td>
                    <td style="padding: 4px 6px; font-size: 11px; border-bottom: 1px solid #f1f5f9; text-align: right; font-weight: bold;">$currency$amtStr</td>
                    <td style="padding: 4px 6px; font-size: 11px; border-bottom: 1px solid #f1f5f9; text-align: right; color: #047857;">$currency$profStr</td>
                </tr>
                """.trimIndent()
            )
        }

        val html = """
        <!DOCTYPE html>
        <html>
        <head>
            <meta charset="utf-8">
            <title>${summary.title}</title>
            <style>
                @page { margin: 10mm; size: A4 portrait; }
                body {
                    font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, Helvetica, Arial, sans-serif;
                    margin: 0;
                    padding: 16px;
                    color: #1e293b;
                    background: #fff;
                    font-size: 12px;
                }
                .header-box {
                    border-bottom: 3px solid #0f766e;
                    padding-bottom: 12px;
                    margin-bottom: 16px;
                    display: flex;
                    justify-content: space-between;
                    align-items: flex-end;
                }
                .business-title { font-size: 22px; font-weight: 800; color: #0f172a; margin: 0; }
                .report-title { font-size: 16px; font-weight: 600; color: #0f766e; margin: 4px 0 0 0; }
                .report-period { font-size: 12px; color: #64748b; margin: 2px 0 0 0; }
                .gen-info { font-size: 10px; color: #94a3b8; text-align: right; }
                
                .kpi-grid {
                    display: grid;
                    grid-template-columns: repeat(4, 1fr);
                    gap: 10px;
                    margin-bottom: 18px;
                }
                .kpi-card {
                    background: #f8fafc;
                    border: 1px solid #e2e8f0;
                    border-radius: 6px;
                    padding: 10px;
                    text-align: center;
                }
                .kpi-label { font-size: 10px; text-transform: uppercase; color: #64748b; font-weight: 600; margin-bottom: 4px; }
                .kpi-value { font-size: 18px; font-weight: 800; color: #0f172a; }
                .kpi-profit { color: #047857; }
                
                .section-title {
                    font-size: 13px;
                    font-weight: 700;
                    color: #334155;
                    margin: 16px 0 8px 0;
                    text-transform: uppercase;
                    letter-spacing: 0.5px;
                }
                table {
                    width: 100%;
                    border-collapse: collapse;
                    margin-bottom: 14px;
                }
                th {
                    background: #f1f5f9;
                    color: #475569;
                    font-size: 10px;
                    text-transform: uppercase;
                    padding: 6px 8px;
                    text-align: left;
                    border-bottom: 2px solid #cbd5e1;
                }
                .footer-sign {
                    margin-top: 36px;
                    display: flex;
                    justify-content: space-around;
                    text-align: center;
                }
                .sign-line {
                    border-top: 1px solid #94a3b8;
                    width: 200px;
                    padding-top: 4px;
                    font-size: 11px;
                    color: #64748b;
                }
            </style>
        </head>
        <body>
            <div class="header-box">
                <div>
                    <h1 class="business-title">${businessName}</h1>
                    <h2 class="report-title">${summary.title}</h2>
                    <p class="report-period">${summary.periodSubtitle}</p>
                </div>
                <div class="gen-info">
                    Emisión: ${generatedAt}<br/>
                    ContaPyME • Contabilidad en Tiempo Real
                </div>
            </div>

            <div class="kpi-grid">
                <div class="kpi-card">
                    <div class="kpi-label">Total Ingresos</div>
                    <div class="kpi-value">$currency$totalRev</div>
                </div>
                <div class="kpi-card">
                    <div class="kpi-label">Costo de Ventas</div>
                    <div class="kpi-value" style="color: #64748b;">$currency$totalCost</div>
                </div>
                <div class="kpi-card" style="background: #ecfdf5; border-color: #a7f3d0;">
                    <div class="kpi-label" style="color: #065f46;">Ganancia Neta</div>
                    <div class="kpi-value kpi-profit">$currency$netProfit</div>
                </div>
                <div class="kpi-card">
                    <div class="kpi-label">Margen Bruto / Cant.</div>
                    <div class="kpi-value">${margin}% <span style="font-size: 12px; font-weight: normal; color: #64748b;">(${summary.salesCount} ventas)</span></div>
                </div>
            </div>

            <div style="display: flex; gap: 16px;">
                <div style="flex: 1;">
                    <div class="section-title">Desglose por Método de Pago</div>
                    <table>
                        <thead>
                            <tr>
                                <th>Método</th>
                                <th style="text-align: right;">Total</th>
                                <th style="text-align: right;">%</th>
                            </tr>
                        </thead>
                        <tbody>
                            $paymentRows
                        </tbody>
                    </table>
                </div>

                <div style="flex: 1.4;">
                    <div class="section-title">Productos Más Vendidos</div>
                    <table>
                        <thead>
                            <tr>
                                <th>Producto</th>
                                <th style="text-align: center;">Cant.</th>
                                <th style="text-align: right;">Ventas</th>
                                <th style="text-align: right;">Ganancia</th>
                            </tr>
                        </thead>
                        <tbody>
                            $productRows
                        </tbody>
                    </table>
                </div>
            </div>

            <div class="section-title">Registro de Transacciones (${summary.salesList.size} ventas)</div>
            <table>
                <thead>
                    <tr>
                        <th>N° Ticket</th>
                        <th>Hora</th>
                        <th>Método</th>
                        <th style="text-align: right;">Total Venta</th>
                        <th style="text-align: right;">Ganancia</th>
                    </tr>
                </thead>
                <tbody>
                    $salesRows
                </tbody>
            </table>

            <div class="footer-sign">
                <div>
                    <div class="sign-line">Firma Administrador</div>
                </div>
                <div>
                    <div class="sign-line">Firma Auditor / Contable</div>
                </div>
            </div>
        </body>
        </html>
        """.trimIndent()

        val jobName = "${summary.title.replace(" ", "_")}_${System.currentTimeMillis()}"
        printHtml(context, jobName, html)
    }

    private fun printHtml(context: Context, jobName: String, htmlContent: String) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
        if (printManager == null) return

        val webView = WebView(context)
        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView, url: String) {
                val printAdapter = view.createPrintDocumentAdapter(jobName)
                val printAttributes = PrintAttributes.Builder()
                    .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                    .setResolution(PrintAttributes.Resolution("res1", "default", 300, 300))
                    .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                    .build()

                printManager.print(jobName, printAdapter, printAttributes)
            }
        }
        webView.loadDataWithBaseURL(null, htmlContent, "text/html", "UTF-8", null)
    }
}
