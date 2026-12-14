#!/bin/bash
# aapt2 -> javac(ecj) -> d8 -> package -> zipalign -> apksigner. No Gradle, no network.
set -eu
BT=/home/sandbox/build/sdk/android-14
AJ=/home/sandbox/build/sdk/android-33-ext5/android.jar
APP=/home/sandbox/islamicsearch/android
OUT=$APP/build
NAME=IslamicSearch-1.4.apk
KS=$APP/islamicsearch.keystore
PASSFILE=$APP/keystore.pass

rm -rf $OUT && mkdir -p $OUT/classes $OUT/dex $OUT/pkg

echo "== aapt2 compile"
$BT/aapt2 compile --dir res -o $OUT/res.zip

echo "== aapt2 link"
$BT/aapt2 link -o $OUT/base.apk -I $AJ --manifest AndroidManifest.xml \
  -R $OUT/res.zip --java $OUT/gen \
  --min-sdk-version 21 --target-sdk-version 33 --version-code 5 --version-name 1.4 \
  --auto-add-overlay

echo "== javac (ecj)"
java -jar /home/sandbox/build/ecj.jar -source 8 -target 8 -bootclasspath $AJ \
  -classpath "$AJ" -nowarn -d $OUT/classes \
  $(find java $OUT/gen -name '*.java')

echo "== d8"
$BT/d8 --lib $AJ --min-api 21 --output $OUT/dex $(find $OUT/classes -name '*.class')

echo "== package"
cp $OUT/base.apk $OUT/app.apk
cp $OUT/dex/classes.dex $OUT/pkg/classes.dex
cp -r assets $OUT/pkg/assets
( cd $OUT/pkg && zip -q -r ../app.apk classes.dex assets )

echo "== zipalign"
$BT/zipalign -f -p 4 $OUT/app.apk $OUT/app-aligned.apk

echo "== keystore"
if [ ! -f "$KS" ]; then
  umask 077
  python3 -c "import secrets;print(secrets.token_urlsafe(24))" > "$PASSFILE"
  PASS=$(cat "$PASSFILE")
  keytool -genkeypair -keystore "$KS" -alias islamicsearch -keyalg RSA -keysize 2048 \
    -validity 10000 -storepass "$PASS" -keypass "$PASS" \
    -dname "CN=Islamic Search Assistant, O=Kamal, C=MA" >/dev/null 2>&1
  echo "generated a new keystore"
fi
chmod 600 "$KS" "$PASSFILE"
PASS=$(cat "$PASSFILE")

echo "== sign"
$BT/apksigner sign --ks "$KS" --ks-pass "pass:$PASS" --key-pass "pass:$PASS" \
  --min-sdk-version 21 --v1-signing-enabled true --v2-signing-enabled true --v3-signing-enabled true \
  --out "$APP/$NAME" $OUT/app-aligned.apk

echo "== verify"
$BT/apksigner verify -v --min-sdk-version 21 --print-certs "$APP/$NAME" | head -12
