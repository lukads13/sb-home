// Preact und htm an einer Stelle, damit jede Seite nur diese Datei braucht.
import { h, render, Fragment } from './fremd/preact.js';
import htm from './fremd/htm.js';

export const html = htm.bind(h);
export { render, Fragment };
export { useState, useEffect, useLayoutEffect, useRef } from './fremd/hooks.js';
