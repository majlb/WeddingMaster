import { after, before, test } from "node:test";
import assert from "node:assert/strict";
import React from "react";
import { renderToStaticMarkup } from "react-dom/server";
import { createServer } from "vite";
import react from "@vitejs/plugin-react";

let server;
let OfferCarousel;
let OfferEditor;
let i18n;
let previousStorage;
let previousWindow;

before(async () => {
  previousStorage = globalThis.localStorage;
  previousWindow = globalThis.window;
  globalThis.localStorage = { getItem: () => null };
  globalThis.window = { location: { protocol: "http:", host: "localhost:5173" } };
  server = await createServer({ configFile: false, plugins: [react()], optimizeDeps: { noDiscovery: true },
    server: { middlewareMode: true, hmr: false }, appType: "custom" });
  ({ default: i18n } = await server.ssrLoadModule("/src/i18n.js"));
  ({ OfferCarousel, OfferEditor } = await server.ssrLoadModule("/src/Offers.jsx"));
});

after(async () => {
  await server?.close();
  globalThis.localStorage = previousStorage;
  globalThis.window = previousWindow;
});

test("offer carousel displays regular and discounted prices and optional end date", () => {
  const offer = { id: 1, serviceName: "Bouquet", supplierName: "Florist", location: "Paris",
    regularPrice: 100, price: 75, currency: "EUR", endDate: "2099-12-31", pricingType: "PERSON" };
  const html = renderToStaticMarkup(React.createElement(OfferCarousel, { offers: [offer], onOpen() {} }));
  assert.match(html, /Bouquet/);
  assert.match(html, /<del>EUR 100<\/del>/);
  assert.match(html, /<b>EUR 75<\/b>/);
  assert.match(html, /2099-12-31/);
  assert.doesNotMatch(renderToStaticMarkup(React.createElement(OfferCarousel, { offers: [] })), /offer-slide/);
});

test("offer editor exposes optional dates and enable control", () => {
  const html = renderToStaticMarkup(React.createElement(OfferEditor, {
    supplierId: 1, service: { id: 2, name: "Bouquet", price: 100, currency: "EUR" },
    onClose() {}, onSaved() {},
  }));
  assert.match(html, /Offer price/);
  assert.match(html, /Start date \(optional\)/);
  assert.match(html, /End date \(optional\)/);
  assert.match(html, /type="checkbox" checked=""/);
});

test("offer labels do not replace the existing quotation action", () => {
  assert.equal(i18n.getFixedT("fr")("makeOffer"), "Faire une offre");
  assert.equal(i18n.getFixedT("fr")("promotionMakeOffer"), "Créer une offre");
});
