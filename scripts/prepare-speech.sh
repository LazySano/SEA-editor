#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
rev=a8d002cfd879315632a579e73f0148d06959de36
mkdir -p speech-deps app/src/main/assets
if [[ ! -f speech-deps/$rev/LICENSE ]]; then
  curl -fLsS --retry 3 "https://codeload.github.com/ggml-org/whisper.cpp/tar.gz/$rev" -o speech-deps/source.tar.gz
  tar -xzf speech-deps/source.tar.gz -C speech-deps
  mv "speech-deps/whisper.cpp-$rev" "speech-deps/$rev"
fi
model=app/src/main/assets/whisper-tiny.bin
digest=818710568da3ca15689e31a743197b520007872ff9576237bda97bd1b469c3d7
if [[ ! -f $model ]] || ! echo "$digest  $model" | sha256sum -c - 2>/dev/null; then
  curl -fLsS --retry 4 "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-tiny-q5_1.bin?download=true" -o speech-deps/model
  echo "$digest  speech-deps/model" | sha256sum -c -
  mv speech-deps/model "$model"
fi
cp speech-deps/$rev/LICENSE app/src/main/assets/whisper-cpp-license.txt
sed 's/^Copyright (c).*/Copyright (c) 2022 OpenAI/' speech-deps/$rev/LICENSE > app/src/main/assets/whisper-model-license.txt
if [[ "${1:-}" == test ]]; then
  mkdir -p app/src/androidTest/assets
  ffmpeg -loglevel error -y -f lavfi -i color=size=160x120:rate=10:duration=16 -itsoffset 3 -i speech-deps/$rev/samples/jfk.wav -c:v mpeg4 -c:a aac -ar 48000 -ac 2 app/src/androidTest/assets/speech.mp4
  printf '1\n00:00:01,250 --> 00:00:03,500\nHello SEA\n' > speech-deps/test.srt
  ffmpeg -loglevel error -y -i app/src/androidTest/assets/speech.mp4 -i speech-deps/test.srt -map 0:v -map 1:s -c:v copy -c:s srt app/src/androidTest/assets/timed.mkv
  # Synthetic Japanese test only. HTS Voice Mei, MMDAgent Project Team (CC BY 3.0).
  curl -fsSL --retry 3 https://raw.githubusercontent.com/hecomi/node-openjtalk/9919a2c574f1183cfa42e02d94d0a26ad5055eb2/voice/mei/mei_normal.htsvoice -o speech-deps/mei.htsvoice
  echo 'こんにちは。今日はとてもいい天気です。明日は友達と一緒に東京に行きます。' | open_jtalk -x /var/lib/mecab/dic/open-jtalk/naist-jdic -m speech-deps/mei.htsvoice -ow speech-deps/japanese.wav
  ffmpeg -loglevel error -y -f lavfi -i color=size=160x120:rate=10:duration=20 -itsoffset 2 -i speech-deps/japanese.wav -c:v mpeg4 -c:a aac -ar 44100 -ac 2 app/src/androidTest/assets/japanese.mp4
fi
