#!/bin/sh
set -eu

# Assemble the static site in the output directory Vercel deploys.
rm -rf dist
mkdir -p dist
cp index.html style.css tour.js minor-tour.mp4 dist/
cp -R downloads assets screens dist/
