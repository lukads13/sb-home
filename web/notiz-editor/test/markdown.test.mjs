import assert from "node:assert/strict"
import test from "node:test"
import { istMarkdown } from "../markdown.js"

test("erkennt Markdown", () => {
  for (const t of ["# Titel", "Das ist **fett** hier", "- eins\n- zwei", "1. eins\n2. zwei", "| a | b |\n|---|---|\n| 1 | 2 |", "[Seite](https://a.at)"]) {
    assert.equal(istMarkdown(t), true, t)
  }
})

test("lässt normalen Text in Ruhe", () => {
  for (const t of ["Parkplatz 3442", "2*3*4 = 24", "#hashtag", "19.1. Treffen", "https://a.at/b_c_d", "- ", "1. November voll nett"]) {
    assert.equal(istMarkdown(t), false, t)
  }
})
