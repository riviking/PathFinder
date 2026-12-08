# Loads seed/user_db into the Atlas database named in services\user-service\.env
$envFile = "services\user-service\.env"
$line = Get-Content $envFile | Where-Object { $_ -like "MONGODB_URI=*" } | Select-Object -First 1
if (-not $line) { Write-Error "MONGODB_URI not found in $envFile"; exit 1 }
$uri = $line.Substring("MONGODB_URI=".Length).Trim()

foreach ($c in 'users','student_profiles','email_dispatches','saved_posts') {
  mongoimport --uri $uri --collection $c --drop --jsonArray --file "seed\user_db\$c.json"
}
mongosh $uri seed\indexes.js