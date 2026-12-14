"""Sends an order confirmation email for every "order placed" event.

Trigger: the ecommerce-order-emails SQS queue, which is subscribed to the order-placed
SNS topic. Each SQS record's body is order-service's OrderCreatedEvent as JSON:

  {"orderId": 12, "userId": 3, "userEmail": "a@b.com", "totalAmount": 1598.00,
   "createdAt": "2026-12-13T10:00:00", "items": [{"productId": 1, "productName": "Yoga Mat",
   "quantity": 2, "price": 799.00}]}

Only the standard library and boto3 (built into the Lambda runtime) are used, so there
is nothing to pip install.
"""
import html
import json
import logging
import os
from decimal import Decimal

import boto3

log = logging.getLogger()
log.setLevel(logging.INFO)

ses = boto3.client("sesv2")
SENDER = os.environ["SENDER_EMAIL"]
SHOP = os.environ.get("SHOP_NAME", "T-mart")


def rupees(value):
    """1598 -> "Rs 1,598.00" (Indian digit grouping is not needed for a receipt)."""
    return f"Rs {Decimal(str(value)):,.2f}"


def build_email(order):
    items = order.get("items") or []
    lines = [f"{i['quantity']} x {i['productName']}  {rupees(Decimal(str(i['price'])) * i['quantity'])}" for i in items]
    total = rupees(order["totalAmount"])
    subject = f"{SHOP}: we received your order #{order['orderId']}"

    text = "\n".join([
        "Thank you for shopping with us!",
        "",
        f"Order #{order['orderId']}",
        *lines,
        f"Total: {total}",
        "",
        "You can see your order any time under My Orders.",
        f"- The {SHOP} team",
    ])
    rows = "".join(f"<li>{html.escape(line)}</li>" for line in lines)
    body_html = (
        f"<h2>Thank you for your order!</h2>"
        f"<p>Order <b>#{order['orderId']}</b></p><ul>{rows}</ul>"
        f"<p><b>Total: {html.escape(total)}</b></p>"
        f"<p>You can see your order any time under My Orders.<br>- The {html.escape(SHOP)} team</p>"
    )
    return subject, text, body_html


def handler(event, context):
    failures = []
    for record in event.get("Records", []):
        try:
            order = json.loads(record["body"])
            to = order.get("userEmail")
            if not to:
                log.warning("Order %s has no email address, skipping", order.get("orderId"))
                continue
            subject, text, body_html = build_email(order)
            ses.send_email(
                FromEmailAddress=SENDER,
                Destination={"ToAddresses": [to]},
                Content={"Simple": {
                    "Subject": {"Data": subject},
                    "Body": {"Text": {"Data": text}, "Html": {"Data": body_html}},
                }},
            )
            log.info("Sent confirmation for order %s", order["orderId"])
        except Exception:
            # Report only this message as failed: SQS retries it, and after 5 tries it moves
            # to the dead-letter queue. The other messages in the batch are done.
            log.exception("Could not send email for message %s", record.get("messageId"))
            failures.append({"itemIdentifier": record["messageId"]})
    return {"batchItemFailures": failures}
