data "aws_region" "current" {}

resource "aws_sqs_queue" "order_management_dlq" {
  name                      = "order-management-queue-dlq"
  message_retention_seconds = 1209600
}

resource "aws_sqs_queue" "order_management_queue" {
  name = "order-management-queue"
  redrive_policy = jsonencode({
    deadLetterTargetArn = aws_sqs_queue.order_management_dlq.arn
    maxReceiveCount     = 3
  })
}

resource "aws_s3_bucket" "order_management_bucket" {
  bucket = "order-management-bucket"
}

resource "aws_s3_bucket_versioning" "order_management_bucket_versioning" {
  bucket = aws_s3_bucket.order_management_bucket.id
  versioning_configuration {
    status = "Enabled"
  }
}

resource "aws_s3_bucket_notification" "order_management_bucket_queue_notifications" {
  bucket = aws_s3_bucket.order_management_bucket.id

  queue {
    id = "order-management-queue-notifications"
    queue_arn = aws_sqs_queue.order_management_queue.arn
    events = ["s3:ObjectCreated:*"]
    filter_prefix = "oms/input/"
  }
  depends_on = [aws_s3_bucket.order_management_bucket, aws_sqs_queue.order_management_queue]
}
