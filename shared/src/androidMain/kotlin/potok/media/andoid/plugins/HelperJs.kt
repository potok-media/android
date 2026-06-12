package potok.media.andoid.plugins

fun getHelperJs(): String {
    return """
        const pendingCallbacks = new Map();
        globalThis.pendingCallbacks = pendingCallbacks;
        globalThis.registeredSources = globalThis.registeredSources || {};
        globalThis.slotRenderCallbacks = globalThis.slotRenderCallbacks || {};

        // Generator runner for async/await workaround
        function wrapGeneratorRunner(fn) {
          if (!fn) return fn;
          return function(...args) {
            let result;
            try {
              result = fn.apply(this, args);
            } catch (e) {
              return Promise.reject(e);
            }
            if (result && typeof result.next === 'function' && typeof result.throw === 'function') {
              return globalThis.runGenerator(result);
            }
            return result;
          };
        }
        globalThis.wrapGeneratorRunner = wrapGeneratorRunner;

        globalThis.runGenerator = function(gen) {
          return new Promise((resolve, reject) => {
            function step(nextFn) {
              let next;
              try {
                next = nextFn();
              } catch (e) {
                return reject(e);
              }
              if (next.done) {
                return resolve(next.value);
              }
              Promise.resolve(next.value).then(
                val => step(() => gen.next(val)),
                err => step(() => gen.throw(err))
              );
            }
            step(() => gen.next());
          });
        };

        // Timers polyfill
        const activeTimers = new Map();
        let nextTimerId = 1;

        globalThis.setTimeout = function(callback, delayMs, ...args) {
          const id = nextTimerId++;
          activeTimers.set(id, { callback: wrapGeneratorRunner(callback), args, type: 'timeout' });
          KotlinBridge.callNative("set_timeout", JSON.stringify({ id: id, delay: delayMs || 0 }), "noop");
          return id;
        };

        globalThis.setInterval = function(callback, delayMs, ...args) {
          const id = nextTimerId++;
          activeTimers.set(id, { callback: wrapGeneratorRunner(callback), args, type: 'interval', delay: delayMs || 0 });
          KotlinBridge.callNative("set_interval", JSON.stringify({ id: id, delay: delayMs || 0 }), "noop");
          return id;
        };

        globalThis.clearTimeout = function(id) {
          if (activeTimers.has(id)) {
            activeTimers.delete(id);
            KotlinBridge.callNative("clear_timer", JSON.stringify({ id: id }), "noop");
          }
        };

        globalThis.clearInterval = globalThis.clearTimeout;

        globalThis.triggerTimer = function(id) {
          const timer = activeTimers.get(id);
          if (!timer) return;
          try {
            timer.callback(...(timer.args || []));
          } catch (e) {
            console.error("Error in timer callback:", e);
          }
          if (timer.type === 'timeout') {
            activeTimers.delete(id);
          }
        };

        // Console polyfill
        globalThis.console = {
          log: function(...args) {
            KotlinBridge.callNative("log_debug", JSON.stringify({ message: args.join(" ") }), "noop");
          },
          error: function(...args) {
            KotlinBridge.callNative("log_error", JSON.stringify({ message: args.join(" ") }), "noop");
          },
          warn: function(...args) {
            KotlinBridge.callNative("log_warn", JSON.stringify({ message: args.join(" ") }), "noop");
          },
          info: function(...args) {
            KotlinBridge.callNative("log_info", JSON.stringify({ message: args.join(" ") }), "noop");
          }
        };

        // Safe Base64 UTF-8 decoder helper (does not rely on atob or TextDecoder)
        globalThis.decodeBase64 = function(str) {
          const chars = 'ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/';
          let buffer = 0, bits = 0, output = '';
          for (let i = 0; i < str.length; i++) {
            const char = str[i];
            if (char === '=') break;
            const value = chars.indexOf(char);
            if (value === -1) continue;
            buffer = (buffer << 6) | value;
            bits += 6;
            if (bits >= 8) {
              bits -= 8;
              const byte = (buffer >> bits) & 0xff;
              output += String.fromCharCode(byte);
            }
          }
          try {
            return decodeURIComponent(escape(output));
          } catch (e) {
            return output;
          }
        };

        globalThis.mapStreamToUI = function(stream, index) {
          if (!stream) return null;
          const voiceTags = stream.voice
            ? String(stream.voice)
                .split(/[,;]+/)
                .map(v => v.trim())
                .filter(Boolean)
                .map(v => {
                  const vLower = v.toLowerCase();
                  let emoji = "🎙️";
                  if (vLower.includes("original") || vLower.includes("japan") || vLower.includes("eng")) {
                    if (vLower.includes("sub") || vLower.includes("суб")) {
                      emoji = "💬";
                    } else {
                      emoji = "🌐";
                    }
                  } else if (vLower.includes("sub") || vLower.includes("суб")) {
                    emoji = "💬";
                  }
                  return { kind: "voice", value: emoji + " " + v };
                })
            : [];

          const seeds = stream.seeds !== undefined ? stream.seeds : stream.seeders;
          const peers = stream.peers !== undefined ? (stream.leechers !== undefined ? stream.leechers : stream.peers) : stream.leechers;
          const provider = stream.provider || stream.tracker || "Источник";
          const sizeBytes = typeof stream.size === 'number' ? stream.size : stream.sizeBytes;

          let seedsVal = (seeds !== undefined && seeds !== null) ? Number(seeds) : null;
          if (isNaN(seedsVal)) seedsVal = null;
          
          let peersVal = (peers !== undefined && peers !== null) ? Number(peers) : null;
          if (isNaN(peersVal)) peersVal = null;

          let sizeBytesVal = (sizeBytes !== undefined && sizeBytes !== null) ? Number(sizeBytes) : null;
          if (isNaN(sizeBytesVal)) sizeBytesVal = null;

          return {
            id: String(stream.url || stream.magnet || stream.hash || (stream.title + "-" + index)),
            title: String(stream.title || "Источник"),
            sizeLabel: stream.quality ? String(stream.quality).toUpperCase() : "",
            sizeBytes: sizeBytesVal,
            tracker: String(provider),
            seeders: seedsVal,
            leechers: peersVal,
            publishDate: stream.publishDate ? String(stream.publishDate) : null,
            tags: [
              ...(stream.kind && stream.kind !== "torrent"
                ? [{ kind: "kind", value: "⚡ " + String((stream.kind === "hls" || stream.kind === "m3u8") ? "M3U8" : stream.kind.toUpperCase()) }]
                : []),
              ...voiceTags,
              ...(stream.tags || [])
            ],
            url: stream.url ? String(stream.url) : null,
            magnet: stream.magnet ? String(stream.magnet) : null,
            hash: stream.hash ? String(stream.hash) : null,
            rawJson: JSON.stringify(stream)
          };
        };

        // base SDK classes representing layout nodes
        class UIComponent {
          constructor(type) {
            this._type = type;
            this._id = type.toLowerCase() + "_" + Math.random().toString(36).substring(2, 9);
            this._visible = true;
            this._disabled = false;
            this._props = {};
          }
          id(v) { this._id = v; return this; }
          padding(v) { this._props.padding = v; return this; }
          margin(v) { this._props.margin = v; return this; }
          width(v) { this._props.width = v; return this; }
          height(v) { this._props.height = v; return this; }
          visible(v) { this._visible = v; return this; }
          disabled(v) { this._disabled = v; return this; }
          flex(v) { this._props.flex = v; return this; }

          compile(path = "root") {
            return {
              type: this._type,
              id: this._id,
              props: {
                visible: this._visible,
                disabled: this._disabled,
                ...this._props
              }
            };
          }
        }

        class LayoutComponent extends UIComponent {
          constructor(type) {
            super(type);
            this._children = [];
          }
          spacing(v) { this._props.spacing = v; return this; }
          alignItems(v) { this._props.alignItems = v; return this; }
          justifyContent(v) { this._props.justifyContent = v; return this; }
          children(elms) { this._children = elms; return this; }
          child(elm) { this._children.push(elm); return this; }

          compile(path = "root") {
            const json = super.compile(path);
            json.children = this._children
              .filter(c => c !== null && c !== undefined)
              .map((c, index) => {
                if (!c || typeof c.compile !== "function") {
                  return {
                    type: "Text",
                    id: "text_fallback_" + index,
                    props: { text: String(c) }
                  };
                }
                return c.compile(path + "/" + c._id);
              });
            return json;
          }
        }

        const makeComponent = (type, propNames = [], isLayout = false) => {
          return (...args) => {
            const comp = isLayout ? new LayoutComponent(type) : new UIComponent(type);
            if (args.length > 0 && propNames.length > 0) {
              comp._props[propNames[0]] = args[0];
            }
            const allProps = [
              ...propNames,
              'value', 'options', 'label', 'placeholder', 'variant', 'size', 'bold',
              'items', 'mediaId', 'numberOfSeasons', 'cast', 'media', 'selectedEpisode',
              'minWidth', 'gap', 'title', 'subtitle', 'level', 'color', 'status',
              'icon', 'inputType', 'type', 'description', 'checked', 'selected',
              'closeOnSelect', 'multiple', 'resetLabel', 'resetValue', 'readOnly',
              'content', 'stream', 'item', 'streams', 'loading', 'showFilters',
              'emptyText', 'nounPlurals', 'message', 'fullscreen', 'playback',
              'isNetworkOffline', 'connectionProfiles', 'activeProfileID',
              'isSettingsLocked', 'countLabel', 'qualityFilter', 'activeTracker',
              'trackers', 'showSort', 'sortOption', 'isOpen', 'backdropSrc',
              'seasonsLoading', 'seasons', 'episode'
            ];
            allProps.forEach(prop => {
              comp[prop] = function(v) {
                comp._props[prop] = v;
                return comp;
              };
            });
            const eventNames = [
              'onClick', 'onChange', 'onEpisodeClick', 'onResetEpisode', 'onPlay',
              'onClose', 'onDetails', 'onSelectStream', 'onCardClick', 'onSeeAllClick',
              'onSelectProfile', 'onStartEdit', 'onDeleteProfile', 'onStartAdd',
              'onClear', 'onRefresh', 'onQualityChange', 'onTrackerChange', 'onSortChange',
              'onApplyOverride', 'onStartEditing'
            ];
            eventNames.forEach(evt => {
              comp[evt] = function(cb) {
                comp[evt + "_callback"] = wrapGeneratorRunner(cb);
                return comp;
              };
            });
            const originalCompile = comp.compile;
            comp.compile = function(path = "root") {
              const compiled = originalCompile.call(comp, path);
              compiled.events = {};
              eventNames.forEach(evt => {
                const callback = comp[evt + "_callback"];
                if (callback) {
                  const eventId = "cb_evt_" + Math.random().toString(36).substring(2, 9);
                  pendingCallbacks.set(eventId, { resolve: callback });
                  compiled.events[evt] = eventId;
                }
              });
              if (Object.keys(compiled.events).length === 0) {
                delete compiled.events;
              }
              return compiled;
            };
            return comp;
          };
        };

        const componentsRegistry = {};
        componentsRegistry.VStack = makeComponent("VStack", [], true);
        componentsRegistry.HStack = makeComponent("HStack", [], true);
        componentsRegistry.Grid = makeComponent("Grid", [], true);
        componentsRegistry.Card = makeComponent("Card", [], true);
        componentsRegistry.Heading = makeComponent("Heading", ["text"]);
        componentsRegistry.Text = makeComponent("Text", ["text"]);
        componentsRegistry.Markdown = makeComponent("Markdown", ["content"]);
        componentsRegistry.Badge = makeComponent("Badge", ["text"]);
        componentsRegistry.StatusRow = makeComponent("StatusRow", ["label"]);
        componentsRegistry.Divider = makeComponent("Divider");
        componentsRegistry.Spacer = makeComponent("Spacer");
        componentsRegistry.Button = makeComponent("Button", ["text"]);
        componentsRegistry.Input = makeComponent("Input", ["name"]);
        componentsRegistry.Toggle = makeComponent("Toggle", ["name"]);
        componentsRegistry.Select = makeComponent("Select", ["name"]);
        componentsRegistry.CodeEditor = makeComponent("CodeEditor", ["name"]);

        componentsRegistry.StreamSkeletonList = makeComponent("StreamSkeletonList");
        componentsRegistry.StreamRow = makeComponent("StreamRow");
        componentsRegistry.StreamRowComponent = makeComponent("StreamRowComponent");
        componentsRegistry.StreamList = makeComponent("StreamList");
        componentsRegistry.MediaCard = makeComponent("MediaCard");
        componentsRegistry.HeroSpotlight = makeComponent("HeroSpotlight");
        componentsRegistry.LoadingSpinner = makeComponent("LoadingSpinner");
        componentsRegistry.EpisodesSection = makeComponent("EpisodesSection");
        componentsRegistry.SeasonEpisodes = makeComponent("SeasonEpisodes");
        componentsRegistry.MediaCast = makeComponent("MediaCast");
        componentsRegistry.MediaOverview = makeComponent("MediaOverview");
        componentsRegistry.MediaRow = makeComponent("MediaRow");
        componentsRegistry.MediaPlayer = makeComponent("MediaPlayer");
        componentsRegistry.ProfileSelector = makeComponent("ProfileSelector");
        componentsRegistry.SearchBar = makeComponent("SearchBar");
        componentsRegistry.StreamFilterBar = makeComponent("StreamFilterBar");
        componentsRegistry.EpisodeSelector = makeComponent("EpisodeSelector");
        componentsRegistry.EpisodeSelectorPopup = makeComponent("EpisodeSelectorPopup");
        componentsRegistry.EpisodeCard = makeComponent("EpisodeCard");

        function isPlainObjectOrArray(val) {
          if (val === null || typeof val !== "object") return false;
          if (Array.isArray(val)) return true;
          const proto = Object.getPrototypeOf(val);
          return proto === Object.prototype || proto === null;
        }
        function createState(init) {
          const listeners = new Set();
          let pendingNotification = false;
          const trigger = () => {
            if (!pendingNotification) {
              pendingNotification = true;
              Promise.resolve().then(() => {
                pendingNotification = false;
                listeners.forEach((fn) => {
                  try {
                    fn();
                  } catch (e) {
                    console.error("[createState] Error in subscriber:", e);
                  }
                });
              });
            }
          };
          const cache = new WeakMap();
          function createDeepProxy(val, onNotify) {
            if (!isPlainObjectOrArray(val)) return val;
            if (cache.has(val)) return cache.get(val);
            const proxy = new Proxy(val, {
              get(target, key, receiver) {
                const result = Reflect.get(target, key, receiver);
                if (result !== null && typeof result === "object") return createDeepProxy(result, onNotify);
                return result;
              },
              set(target, key, value, receiver) {
                if (target[key] !== value) {
                  const success = Reflect.set(target, key, value, receiver);
                  if (success) onNotify();
                  return success;
                }
                return true;
              },
              deleteProperty(target, key) {
                const hasKey = Reflect.has(target, key);
                const success = Reflect.deleteProperty(target, key);
                if (hasKey && success) onNotify();
                return success;
              }
            });
            cache.set(val, proxy);
            return proxy;
          }
          const rootProxy = createDeepProxy(init, trigger);
          Object.defineProperty(rootProxy, "${'$'}subscribe", {
            value: (fn) => {
              listeners.add(fn);
              return () => {
                listeners.delete(fn);
              };
            },
            enumerable: false,
            writable: false,
            configurable: false
          });
          return rootProxy;
        }

        globalThis.PotokSDK = {
          createState: createState,
          config: {
            searchEngineURL: "",
            playerServerURL: ""
          },
          http: {
            get(url, headers) {
              return new Promise((resolve, reject) => {
                const callbackId = "cb_" + Math.random().toString(36).substr(2, 9);
                pendingCallbacks.set(callbackId, { resolve, reject });
                KotlinBridge.callNative("http_get", JSON.stringify({ url, headers }), callbackId);
              });
            },
            post(url, body, headers) {
              return new Promise((resolve, reject) => {
                const callbackId = "cb_" + Math.random().toString(36).substr(2, 9);
                pendingCallbacks.set(callbackId, { resolve, reject });
                KotlinBridge.callNative("http_post", JSON.stringify({ url, body, headers }), callbackId);
              });
            }
          },
          storage: {
            local: {
              getItem(key) {
                return new Promise((resolve, reject) => {
                  const callbackId = "cb_" + Math.random().toString(36).substr(2, 9);
                  pendingCallbacks.set(callbackId, { resolve, reject });
                  KotlinBridge.callNative("storage_get", JSON.stringify({ key: key }), callbackId);
                });
              },
              setItem(key, value) {
                return new Promise((resolve, reject) => {
                  const callbackId = "cb_" + Math.random().toString(36).substr(2, 9);
                  pendingCallbacks.set(callbackId, { resolve, reject });
                  KotlinBridge.callNative("storage_set", JSON.stringify({ key: key, value: value }), callbackId);
                });
              }
            }
          },
          
          // Scoped SDK creator helper
          createScopedSdk(pluginId) {
            return {
              ...globalThis.PotokSDK,
              storage: {
                local: {
                  getItem(key) {
                    return new Promise((resolve, reject) => {
                      const callbackId = "cb_" + Math.random().toString(36).substr(2, 9);
                      pendingCallbacks.set(callbackId, { resolve, reject });
                      KotlinBridge.callNative("storage_get", JSON.stringify({ pluginId: pluginId, key: key }), callbackId);
                    });
                  },
                  setItem(key, value) {
                    return new Promise((resolve, reject) => {
                      const callbackId = "cb_" + Math.random().toString(36).substr(2, 9);
                      pendingCallbacks.set(callbackId, { resolve, reject });
                      KotlinBridge.callNative("storage_set", JSON.stringify({ pluginId: pluginId, key: key, value: value }), callbackId);
                    });
                  }
                }
              },
              http: {
                get(url, headers) {
                  return new Promise((resolve, reject) => {
                    const callbackId = "cb_" + Math.random().toString(36).substr(2, 9);
                    pendingCallbacks.set(callbackId, { resolve, reject });
                    KotlinBridge.callNative("http_get", JSON.stringify({ url, headers, pluginId: pluginId }), callbackId);
                  });
                },
                post(url, body, headers) {
                  return new Promise((resolve, reject) => {
                    const callbackId = "cb_" + Math.random().toString(36).substr(2, 9);
                    pendingCallbacks.set(callbackId, { resolve, reject });
                    KotlinBridge.callNative("http_post", JSON.stringify({ url, body, headers, pluginId: pluginId }), callbackId);
                  });
                }
              },
              ui: {
                ...globalThis.PotokSDK.ui,
                showHUD(type, message) {
                  KotlinBridge.callNative("show_hud", JSON.stringify({ type, message, pluginId: pluginId }), "noop");
                },
                navigateTo(to, state) {
                  KotlinBridge.callNative("log_debug", JSON.stringify({ message: "[ScopedSDK.navigateTo] to=" + to + " pluginId=" + pluginId }), "noop");
                  KotlinBridge.callNative("navigate_to", JSON.stringify({ to, state, pluginId: pluginId }), "noop");
                }
              },
              registerSlotContribution(cfg) {
                KotlinBridge.callNative("register_slot_contribution", JSON.stringify({ id: cfg.id, slotName: cfg.slotName, pluginId: pluginId }), "noop");
                globalThis.slotRenderCallbacks[cfg.id] = wrapGeneratorRunner(cfg.render);
              }
            };
          },
          streams: {
            registerStreamSource(source) {
              for (let key in source) {
                if (typeof source[key] === 'function') {
                  source[key] = wrapGeneratorRunner(source[key]);
                }
              }
              globalThis.registeredSources[source.id] = source;
              KotlinBridge.callNative("register_source", JSON.stringify({ id: source.id, name: source.name, supportedTypes: source.supportedTypes || ["movie", "tv"] }), "noop");
            }
          },
          ui: {
            components: componentsRegistry,
            render(root, slotId) {
              const payload = root.compile(slotId || "default");
              KotlinBridge.callNative("slot_render_response", JSON.stringify({ slotId: slotId || "default", layout: payload }), "noop");
            },
            showHUD(type, message) {
              KotlinBridge.callNative("show_hud", JSON.stringify({ type, message }), "noop");
            },
            playVideo(playback) {
              KotlinBridge.callNative("play_video", JSON.stringify(playback), "noop");
            },
            showEpisodeSelector(cfg) {
              const scopeId = "ep_selector_" + Math.random().toString(36).substring(2, 9);
              if (cfg.onPlay) {
                pendingCallbacks.set(scopeId + "_onPlay", { resolve: cfg.onPlay });
              }
              if (cfg.onClose) {
                pendingCallbacks.set(scopeId + "_onClose", { resolve: cfg.onClose });
              }
              KotlinBridge.callNative("show_episode_selector", JSON.stringify({
                scopeId: scopeId,
                title: cfg.title,
                episodes: cfg.episodes,
                seasons: cfg.seasons,
                seasonsLoading: cfg.seasonsLoading
              }), "noop");
            },
            navigateTo(to, state) {
              KotlinBridge.callNative("log_debug", JSON.stringify({ message: "[GlobalSDK.navigateTo] to=" + to }), "noop");
              KotlinBridge.callNative("navigate_to", JSON.stringify({ to, state }), "noop");
            },
            setAccentTheme(themeId) {
              KotlinBridge.callNative("set_accent_theme", JSON.stringify({ themeId }), "noop");
            },
            registerThemes(themes) {
              KotlinBridge.callNative("register_themes", JSON.stringify({ themes }), "noop");
            }
          },
          registerPlugin(meta) {
            KotlinBridge.callNative("register_plugin", JSON.stringify(meta), "noop");
          },
          registerSource(cfg) {
            const lookup = cfg.lookup;
            for (let key in lookup) {
              if (typeof lookup[key] === 'function') {
                lookup[key] = wrapGeneratorRunner(lookup[key]);
              }
            }
            globalThis.registeredSources[cfg.id] = lookup;
            KotlinBridge.callNative("register_source", JSON.stringify({ id: cfg.id, name: cfg.name, supportedTypes: cfg.supportedTypes }), "noop");
          },
          registerSlotContribution(cfg) {
            KotlinBridge.callNative("register_slot_contribution", JSON.stringify({ id: cfg.id, slotName: cfg.slotName }), "noop");
            globalThis.slotRenderCallbacks[cfg.id] = wrapGeneratorRunner(cfg.render);
          }
        };

        globalThis.resolveCallback = function(callbackId, resultJson, errorMsg) {
          const cb = pendingCallbacks.get(callbackId);
          if (!cb) return;
          pendingCallbacks.delete(callbackId);
          if (errorMsg) {
            cb.reject(new Error(errorMsg));
          } else {
            cb.resolve(resultJson ? JSON.parse(resultJson) : undefined);
          }
        };

        globalThis.triggerSlotRender = function(slotId, propsJson) {
          KotlinBridge.callNative("log_debug", JSON.stringify({ message: "[triggerSlotRender] slotId=" + slotId + " hasCallback=" + !!globalThis.slotRenderCallbacks[slotId] }), "noop");
          const render = globalThis.slotRenderCallbacks[slotId];
          if (!render) {
            KotlinBridge.callNative("log_warn", JSON.stringify({ message: "[triggerSlotRender] No render callback for slotId=" + slotId + ", available slots: " + Object.keys(globalThis.slotRenderCallbacks).join(", ") }), "noop");
            return;
          }
          try {
            const props = JSON.parse(propsJson);
            const res = render(props);
            if (res && res.layout) {
              const layoutPayload = res.layout.compile(slotId);
              KotlinBridge.callNative("log_debug", JSON.stringify({ message: "[triggerSlotRender] Compiled layout for slotId=" + slotId + ", type=" + layoutPayload.type }), "noop");
              KotlinBridge.callNative("slot_render_response", JSON.stringify({
                slotId: slotId,
                label: res.label,
                icon: res.icon,
                layout: layoutPayload
              }), "noop");
            } else {
              KotlinBridge.callNative("log_warn", JSON.stringify({ message: "[triggerSlotRender] render returned no layout for slotId=" + slotId }), "noop");
            }
          } catch(e) {
            KotlinBridge.callNative("log_error", JSON.stringify({ message: "[triggerSlotRender] Error for slotId=" + slotId + ": " + (e.message || e) }), "noop");
          }
        };

        globalThis.triggerUIEvent = function(callbackId, eventDataJson) {
          KotlinBridge.callNative("log_debug", JSON.stringify({ message: "[triggerUIEvent] callbackId=" + callbackId + " found=" + pendingCallbacks.has(callbackId) }), "noop");
          const cb = pendingCallbacks.get(callbackId);
          if (cb && cb.resolve) {
            try {
              const result = cb.resolve(eventDataJson ? JSON.parse(eventDataJson) : undefined);
              KotlinBridge.callNative("log_debug", JSON.stringify({ message: "[triggerUIEvent] callback resolved successfully, result type=" + typeof result }), "noop");
            } catch(e) {
              KotlinBridge.callNative("log_error", JSON.stringify({ message: "[triggerUIEvent] callback error: " + (e.message || e) }), "noop");
            }
          } else {
            KotlinBridge.callNative("log_warn", JSON.stringify({ message: "[triggerUIEvent] No callback found for " + callbackId + ", pendingCallbacks size=" + pendingCallbacks.size }), "noop");
          }
        };
    """.trimIndent()
}
