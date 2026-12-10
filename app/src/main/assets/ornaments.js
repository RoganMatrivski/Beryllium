// Recolors ornament images (dividers, scene breaks, chapter-head art) to the theme's text color.
// Rules come from a survey of ~30k images across 964 books; first match wins:
//   1. cover / illustration page (normalized books mark these) -> leave alone
//   2. figure.ornament or div.scene-break                      -> ornament
//   3. longest side <= 300 px                                  -> ornament
//   4. height / width < 0.5 (wide and short)                   -> ornament
//   5. anything else                                           -> leave alone
// Ornaments with real color in them are left alone too.
(() => {
  const MAX_SIDE = 300;
  const WIDE = 0.5;
  const MAX_COLORED = 0.05; // share of clearly colored pixels before we give up
  const MAX_PIXELS = 4e6;   // skip huge images rather than stall the page

  function isOrnament(img) {
    const page = img.closest('section[data-page]')?.dataset.page;
    if (page === 'cover' || page === 'illustration') return false;
    if (img.closest('figure.ornament, div.scene-break')) return true;
    const w = img.naturalWidth, h = img.naturalHeight;
    if (!w || !h) return false;
    return Math.max(w, h) <= MAX_SIDE || h / w < WIDE;
  }

  // A black-on-transparent mask of the image, or null if it's colored or unreadable.
  function maskOf(img) {
    const w = img.naturalWidth, h = img.naturalHeight;
    if (w * h > MAX_PIXELS) return null;
    const canvas = document.createElement('canvas');
    canvas.width = w;
    canvas.height = h;
    const ctx = canvas.getContext('2d', { willReadFrequently: true });
    ctx.drawImage(img, 0, 0);
    let data;
    try {
      data = ctx.getImageData(0, 0, w, h);
    } catch (e) {
      return null; // another origin: the canvas can't read it
    }
    const p = data.data;
    let colored = 0, seeThrough = 0;
    for (let i = 0; i < p.length; i += 4) {
      const r = p[i], g = p[i + 1], b = p[i + 2], a = p[i + 3];
      if (a > 32 && Math.max(r, g, b) - Math.min(r, g, b) > 48) colored++;
      if (a < 250) seeThrough++;
    }
    const n = w * h;
    if (colored / n > MAX_COLORED) return null;
    // Transparent art already has its shape in alpha (and may be white lines); opaque art is
    // black on white, so darkness becomes the shape.
    const useAlpha = seeThrough / n > 0.1;
    for (let i = 0; i < p.length; i += 4) {
      const a = p[i + 3];
      const shape = useAlpha ? a : (255 - (0.299 * p[i] + 0.587 * p[i + 1] + 0.114 * p[i + 2])) * a / 255;
      p[i] = p[i + 1] = p[i + 2] = 0;
      p[i + 3] = shape;
    }
    ctx.putImageData(data, 0, 0);
    return canvas.toDataURL();
  }

  function recolor(img) {
    if (img.dataset.berylliumOrnament || !isOrnament(img)) return;
    const mask = maskOf(img);
    img.dataset.berylliumOrnament = mask ? 'recolored' : 'skipped';
    if (!mask) return;
    // Keep the image's own size, push its pixels out of the box, and paint the text color
    // through the mask instead, so it follows theme changes without redoing this.
    // Important: Readium CSS clears image backgrounds with !important.
    const set = (name, value) => img.style.setProperty(name, value, 'important');
    set('object-position', '-99999px 0');
    set('background-color', 'currentColor');
    set('background-clip', 'content-box');
    for (const pre of ['-webkit-mask', 'mask']) {
      set(pre + '-image', `url(${mask})`);
      set(pre + '-size', '100% 100%');
      set(pre + '-repeat', 'no-repeat');
      set(pre + '-origin', 'content-box');
      set(pre + '-clip', 'content-box');
    }
  }

  function scan() {
    for (const img of document.images) {
      if (img.complete) recolor(img);
      else img.addEventListener('load', () => recolor(img), { once: true });
    }
  }

  if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', scan);
  else scan();
})();
