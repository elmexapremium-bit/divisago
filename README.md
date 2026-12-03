# DivisaGo

Conversor de divisas para Android: más de 200 divisas, oro, plata y criptomonedas,
calculadora integrada, favoritas, gráficos (1 día a máximo), noticias por divisa y temas.

**Sin anuncios, sin Firebase, sin rastreadores, sin compras y sin cuentas.** Solo pide
internet (para las cotizaciones) y permiso para instalar sus propias actualizaciones.

## Fuentes de datos (gratuitas y sin clave)
- Tasas diarias: [Exchange API](https://github.com/fawazahmed0/exchange-api) (jsDelivr y espejo en Cloudflare)
- Cotización en directo y gráficos: Yahoo Finance
- Gráficos de respaldo: Banco Central Europeo vía [Frankfurter](https://frankfurter.dev)
- Noticias: RSS de Google Noticias, en español

## Compilación
Cada push a `main` compila con GitHub Actions y, si están los secretos de firma
(`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`), publica el APK
en Releases. La app busca ahí sus actualizaciones.
