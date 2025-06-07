data "aws_region" "current" {}

resource "aws_sqs_queue" "order_management_queue" {
  name = "order-management-queue"
}

resource "aws_s3_bucket" "order_management_bucket" {
  bucket = "order-management-bucket"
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
