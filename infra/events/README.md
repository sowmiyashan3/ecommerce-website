# infra/events: "order placed" events (SNS + SQS + email Lambda)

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

## Apply it (only when you are ready)

From this folder, with your usual AWS CLI profile:

```bash
terraform init -backend-config="bucket=ecommerce-tfstate-<account id>"
terraform plan  -var="sender_email=you@example.com"
terraform apply -var="sender_email=you@example.com"
```

Optional: add `-var="admin_alert_email=you@example.com"` to get a raw email for every order.

Then:

1. Open the email from AWS ("Amazon Web Services – Email Address Verification Request")
   and click the link. SES won't send from an unverified address.
2. **SES sandbox:** new AWS accounts can only send TO verified addresses too. For testing,
   place orders with the same email you verified. To email any customer, request production
   access in the SES console (Account dashboard > Request production access).
3. Put the outputs in the services' environment (ECS task definitions later):
   - order-service: `AWS_ENABLED=true`, `ORDER_PLACED_TOPIC_ARN=<order_placed_topic_arn>`
   - product-service: `AWS_ENABLED=true`, `STOCK_UPDATES_QUEUE_URL=<stock_updates_queue_url>`
   - attach the `backend_policy_arn` policy to both services' task roles.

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

## Not automatic

The `infra.yml` GitHub workflow only runs `infra/frontend`. Pushing this folder does NOT
apply it.
