import { useEffect, useState } from "react";
import { useTranslation } from "react-i18next";
import { offersApi, resolveMediaUrl } from "./api.js";
import "./offers.css";

export function OfferCarousel({ offers, onOpen, error }) {
  const { t } = useTranslation();
  const [index, setIndex] = useState(0);
  const [paused, setPaused] = useState(false);
  useEffect(() => {
    if (paused || offers.length < 2 || window.matchMedia("(prefers-reduced-motion: reduce)").matches) return undefined;
    const timer = window.setInterval(() => setIndex((current) => (current + 1) % offers.length), 6000);
    return () => window.clearInterval(timer);
  }, [offers.length, paused]);
  if (error) return <p className="offers-error" role="alert">{t("offersLoadError")}</p>;
  if (!offers.length) return null;
  const visibleIndex = index % offers.length;
  const offer = offers[visibleIndex];
  return <section className="offers-section" aria-label={t("specialOffers")} onMouseEnter={() => setPaused(true)}
    onMouseLeave={() => setPaused(false)} onFocus={() => setPaused(true)}
    onBlur={(event) => { if (!event.currentTarget.contains(event.relatedTarget)) setPaused(false); }}>
    <div className="offers-heading"><div><span className="eyebrow">{t("offersEyebrow")}</span><h2>{t("specialOffers")}</h2></div>
      {offers.length > 1 && <div className="offers-controls">
        <button type="button" onClick={() => setIndex((visibleIndex + offers.length - 1) % offers.length)} aria-label={t("previousOffer")}>‹</button>
        <span>{visibleIndex + 1} / {offers.length}</span>
        <button type="button" onClick={() => setIndex((visibleIndex + 1) % offers.length)} aria-label={t("nextOffer")}>›</button>
      </div>}
    </div>
    <button className={`offer-slide${offer.imageUrl ? "" : " offer-slide-no-image"}`} type="button" onClick={() => onOpen(offer)}>
      {offer.imageUrl && <img src={resolveMediaUrl(offer.imageUrl)} alt="" />}
      <span className="offer-slide-copy">
        <span className="offer-tag">{t("specialOffer")}</span>
        <strong>{offer.serviceName}</strong><span>{offer.supplierName} · {offer.location}</span>
        {offer.description && <span className="offer-description">{offer.description}</span>}
        <span className="offer-prices"><del>{offer.currency} {offer.regularPrice}</del> <b>{offer.currency} {offer.price}</b></span>
        {offer.pricingType && <span>{t(`pricingOffer_${offer.pricingType}`)}</span>}
        {offer.endDate && <span>{t("offerEnds", { date: offer.endDate })}</span>}
        <span className="offer-view">{t("viewOffer")} →</span>
      </span>
    </button>
  </section>;
}

export function OfferEditor({ supplierId, service, offer, onClose, onSaved }) {
  const { t } = useTranslation();
  const [price, setPrice] = useState(offer?.price ?? "");
  const [startDate, setStartDate] = useState(offer?.startDate || "");
  const [endDate, setEndDate] = useState(offer?.endDate || "");
  const [active, setActive] = useState(offer ? !["INACTIVE", "EXPIRED"].includes(offer.status) : true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState("");

  async function submit(event) {
    event.preventDefault();
    setSaving(true);
    setError("");
    try {
      const { data } = await offersApi.save(supplierId, service.id, {
        price: Number(price), startDate: startDate || null, endDate: endDate || null, active,
      });
      onSaved(data);
    } catch (requestError) {
      setError(requestError.response?.data?.detail || t("offerSaveError"));
    } finally {
      setSaving(false);
    }
  }
  return <div className="modal-backdrop" onMouseDown={(event) => event.target === event.currentTarget && onClose()}>
    <section className="booking-modal offer-editor" role="dialog" aria-modal="true" aria-labelledby="offer-editor-title">
      <button className="modal-close" type="button" onClick={onClose} aria-label={t("closeDialog")}>×</button>
      <h2 id="offer-editor-title">{t(offer ? "promotionEditOffer" : "promotionMakeOffer")}</h2>
      <p>{service.name} · {t("regularPrice")}: {service.currency} {service.price}</p>
      <form onSubmit={submit}>
        <label>{t("offerPrice")}<input type="number" min="0" step="0.01" value={price}
          onChange={(event) => setPrice(event.target.value)} required /></label>
        <label>{t("offerStartDate")}<input type="date" value={startDate} onChange={(event) => setStartDate(event.target.value)} /></label>
        <label>{t("offerEndDate")}<input type="date" value={endDate} onChange={(event) => setEndDate(event.target.value)} /></label>
        <p>{t("offerDateHelp")}</p>
        <label className="offer-active"><input type="checkbox" checked={active} onChange={(event) => setActive(event.target.checked)} />{t("offerEnabled")}</label>
        {offer && <p>{t("offerStatus")}: {t(`offerStatus_${offer.status}`)}</p>}
        {error && <p className="auth-error" role="alert">{error}</p>}
        <button className="primary-button" disabled={saving}>{t(saving ? "saving" : "saveOffer")}</button>
      </form>
    </section>
  </div>;
}
