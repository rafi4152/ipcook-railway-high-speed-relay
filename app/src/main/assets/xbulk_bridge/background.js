browser.runtime.onMessage.addListener(async (msg, sender) => {
  if (!msg || msg.action !== "GET_ISOLATED_COOKIES") return null;
  try {
    const storeId = sender && sender.tab ? sender.tab.cookieStoreId : undefined;
    const q1 = storeId ? { domain: "x.com", storeId } : { domain: "x.com" };
    const q2 = storeId ? { domain: "twitter.com", storeId } : { domain: "twitter.com" };
    const c1 = await browser.cookies.getAll(q1);
    const c2 = await browser.cookies.getAll(q2);
    const all = [...c1, ...c2];
    let auth_token = "", ct0 = "", twid = "";
    for (const c of all) {
      if (c.name === "auth_token" && c.value) auth_token = c.value;
      if (c.name === "ct0" && c.value) ct0 = c.value;
      if (c.name === "twid" && c.value) twid = c.value;
    }
    return { auth_token, ct0, twid, storeId: storeId || "default" };
  } catch (e) {
    return { error: String(e) };
  }
});
