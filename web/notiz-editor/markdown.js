/** Sieht reiner Text so aus, als wäre er Markdown (z. B. aus einem KI-Chat)? */
export function istMarkdown(text) {
  return (
    /^ {0,3}#{1,6} \S/m.test(text) ||
    /\*\*[^*\n]+\*\*/.test(text) ||
    /^\s*[-*+] \S/m.test(text) ||
    /^\s*\d{1,3}[.)] \S.*\n\s*\d{1,3}[.)] \S/m.test(text) ||
    /^\s*\|.+\|\s*\n\s*\|[\s:|-]+\|/m.test(text) ||
    /^```/m.test(text) ||
    /\[[^\]\n]+\]\(https?:\/\/[^\s)]+\)/.test(text)
  )
}
