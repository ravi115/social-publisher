# HTTPS redirect (AWS Lambda Function URL)

Not deployed automatically. To deploy:

1. Create a Lambda function (Node.js 22) with a basic execution role and paste `index.mjs`.
2. Add a Function URL with auth type `NONE` (the platform's browser redirect carries no AWS credentials).
3. Set `OAUTH_REDIRECT_BASE` in `.env` to the Function URL, without a trailing slash.
4. Register `<function-url>/callback/<platform>` in each developer app.
