# Hosting estático (CDN + HTTPS) para el build de React. Despliegue manual
# (sin repository conectado): el script scripts/deploy-frontend.sh sube un
# .zip ya compilado (guía 1.2.9e).
resource "aws_amplify_app" "front" {
  name     = "dsy1107-talleres360-${var.estudiante}"
  platform = "WEB"

  # Una SPA sirve index.html para cualquier ruta que no sea un archivo
  # estático conocido; sin esto, cualquier ruta que no sea "/" da 404.
  custom_rule {
    source = "</^[^.]+$|\\.(?!(css|gif|ico|jpg|js|png|txt|svg|woff|woff2|ttf|map|json|webp)$)([^.]+$)/>"
    target = "/index.html"
    status = "200"
  }
}

resource "aws_amplify_branch" "main" {
  app_id      = aws_amplify_app.front.id
  branch_name = "main"
  framework   = "React"
  stage       = "PRODUCTION"
}
