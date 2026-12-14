# infra/backend/events: "order placed" events (SNS + SQS + email Lambda)

Nothing here is needed to run the shop locally. Locally (`AWS_ENABLED=false`) order-service
only LOGS the event. Apply this when the backend runs on AWS.

## What it creates

```
order-service ──publish──▶ SNS topic ecommerce-order-placed
                                │ (SNS copies each message to every subscriber)
             ┌──────────────────┼───────────────────────────┐
             ▼                  ▼                           ▼ (optional)
  SQS ecommerce-order-emails   SQS ecommerce-stock-updates   email to admin_alert_email
             │                  │
             ▼                  ▼
  Lambda ecommerce-order-email  product-service (StockUpdateListener)
  sends the confirmation        lowers stock_quantity
  with Amazon SES
```

Each queue has a `-dlq` (dead-letter queue). Messages that fail 5 times land there.

## Apply it

See **Step 5** in [../README.md](../README.md): it's applied with the Backend infrastructure
workflow (layer `events`), and the `SES_SENDER_EMAIL` GitHub secret becomes `sender_email`.
The services layer then wires order-service and product-service to it.

**SES sandbox:** new AWS accounts can only send TO verified addresses. For testing, place
orders as a user whose email is verified in SES. To email any customer, request production
access in the SES console (Account dashboard > Request production access).

## Test it without the backend

Publish a fake order straight to the topic (use the email you verified):

```bash
aws sns publish --topic-arn "$(terraform output -raw order_placed_topic_arn)" \
  --message '{"orderId":1,"userEmail":"you@example.com","totalAmount":799.00,"items":[{"productId":1,"productName":"Yoga Mat","quantity":1,"price":799.00}]}'
```

You should get the confirmation email within a few seconds. The stock-updates queue will
also hold one message (nothing reads it until product-service runs on AWS):

```bash
aws sqs get-queue-attributes --attribute-names ApproximateNumberOfMessages \
  --queue-url "$(terraform output -raw stock_updates_queue_url)"
```

Lambda logs: CloudWatch > Log groups > `/aws/lambda/ecommerce-order-email`.

## Cost

Free tier covers this easily: SNS and SQS have 1 million free requests a month, Lambda
1 million invocations, and SES costs $0.10 per 1,000 emails. Long polling from
product-service makes about 130,000 SQS requests a month while it runs.
