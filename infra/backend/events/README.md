# events: "order placed" messages

```
order-service ──▶ SNS ecommerce-order-placed
                     ├─▶ SQS ecommerce-order-emails ──▶ Lambda ecommerce-order-email ──▶ SES email
                     ├─▶ SQS ecommerce-stock-updates ─▶ product-service lowers stock
                     └─▶ admin email (optional, ADMIN_ALERT_EMAIL)
```

Each queue has a `-dlq` for messages that fail 5 times. Locally (`AWS_ENABLED=false`)
order-service only logs the event.

SES starts in sandbox mode: it only sends to verified addresses until production access
is granted in the SES console.
