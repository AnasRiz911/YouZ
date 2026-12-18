browser.runtime.onMessage.addListener(m => browser.runtime.sendNativeMessage("youz", typeof m === "object" ? m : {}));
