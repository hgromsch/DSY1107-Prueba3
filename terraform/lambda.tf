data "aws_caller_identity" "actual" {}

data "archive_file" "user_token_ms" {
  type        = "zip"
  source_dir  = "${path.module}/user-token-ms"
  output_path = "${path.module}/.build/user-token-ms.zip"
}

# En el Learner Lab no se pueden crear roles IAM: se reutiliza LabRole, que
# ya existe y tiene permiso para escribir en CloudWatch Logs.
resource "aws_lambda_function" "user_token_ms" {
  function_name    = "user-token-ms-${var.estudiante}"
  role             = "arn:aws:iam::${data.aws_caller_identity.actual.account_id}:role/LabRole"
  handler          = "index.handler"
  runtime          = "nodejs20.x"
  filename         = data.archive_file.user_token_ms.output_path
  source_code_hash = data.archive_file.user_token_ms.output_base64sha256
  timeout          = 5
}

# Sin este permiso, Cognito no puede invocar el Lambda y el login falla sin
# ningún mensaje que lo explique (guía 1.3.11).
resource "aws_lambda_permission" "cognito_invoca_lambda" {
  statement_id  = "AllowCognitoInvoke"
  action        = "lambda:InvokeFunction"
  function_name = aws_lambda_function.user_token_ms.function_name
  principal     = "cognito-idp.amazonaws.com"
  source_arn    = aws_cognito_user_pool.pool.arn
}
