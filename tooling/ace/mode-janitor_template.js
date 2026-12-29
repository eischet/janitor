// noinspection JSUnusedGlobalSymbols

/*
 * ACE editor modes for Janitor templates (see com.eischet.janitor.template.TemplateParser): text of some host language with
 * Janitor code in <% statements %>, <%= expressions %> and ${expressions}, and comments in <%-- --%>.
 *
 * The embedding is a function that works on the highlighting rules of any host language. This file builds two modes with it:
 *
 *   ace/mode/janitor_template        plain text as the host
 *   ace/mode/janitor_template_html   HTML as the host
 *
 * Both need mode-janitor.js, the HTML mode needs ACE's mode-html.js as well. ACE does not load the files a mode depends on,
 * so load them, and this file, before selecting a mode:
 *
 *   ace.config.loadModule(["mode", "ace/mode/janitor"], function () {
 *       ace.config.loadModule(["mode", "ace/mode/html"], function () {
 *           ace.config.loadModule(["mode", "ace/mode/janitor_template"], function () {
 *               session.setMode("ace/mode/janitor_template_html");
 *           });
 *       });
 *   });
 */

ace.define("ace/mode/janitor_template_embedding",
    ["require", "exports", "module", "ace/mode/janitor_highlight_rules", "ace/mode/janitor"],
    function (require, exports, module) {
        "use strict";

        var JanitorHighlightRules = require("ace/mode/janitor_highlight_rules").JanitorHighlightRules;
        var JanitorMode = require("ace/mode/janitor").Mode;

        var DELIMITER = "markup.list.meta.tag";

        // the prefixes of the states of embedded code: in <% %> and <%= %>, and in ${}
        var BLOCK = "janitor-";
        var DOLLAR = "janitor-dollar-";
        var COMMENT = "janitor-template-comment";

        /*
         * Adds the template syntax to the rules of a host language; call it before normalizeRules(). The code starts in every
         * state of the host, as the parser finds it anywhere in the text, e.g. in the value of an HTML attribute. It ends at
         * the first %> or }, even inside a string of the code, which is what the parser does, too.
         */
        exports.embedJanitor = function (rules) {
            for (var state in rules.$rules) {
                rules.$rules[state].unshift(
                    {token: "comment", regex: "<%--", push: COMMENT},
                    {token: DELIMITER, regex: "<%=?", push: BLOCK + "start"},
                    // the parser takes ${} for text
                    {token: DELIMITER, regex: "\\$\\{(?!\\})", push: DOLLAR + "start"}
                );
            }
            rules.$rules[COMMENT] = [
                {token: "comment", regex: "--%>", next: "pop"},
                {defaultToken: "comment"}
            ];
            rules.embedRules(JanitorHighlightRules, BLOCK, [{token: DELIMITER, regex: "%>", next: "pop"}]);
            rules.embedRules(JanitorHighlightRules, DOLLAR, [{token: DELIMITER, regex: "\\}", next: "pop"}]);
        };

        /*
         * Makes a mode treat the embedded code as Janitor: comment toggling, indentation and outdenting follow the code the
         * cursor is in.
         */
        exports.delegateToJanitor = function (mode) {
            var delegates = {};
            // the longer prefix first: a state of the shorter one must not be taken for one of the longer
            delegates[DOLLAR] = JanitorMode;
            delegates[BLOCK] = JanitorMode;
            mode.createModeDelegates(delegates);
        };
    });

ace.define("ace/mode/janitor_template",
    ["require", "exports", "module", "ace/lib/oop", "ace/mode/text", "ace/mode/text_highlight_rules",
        "ace/mode/janitor_template_embedding"],
    function (require, exports, module) {
        "use strict";

        var oop = require("ace/lib/oop");
        var TextMode = require("ace/mode/text").Mode;
        var TextHighlightRules = require("ace/mode/text_highlight_rules").TextHighlightRules;
        var embedding = require("ace/mode/janitor_template_embedding");

        var TemplateTextHighlightRules = function () {
            this.$rules = {
                "start": [
                    {defaultToken: "text"}
                ]
            };
            embedding.embedJanitor(this);
            this.normalizeRules();
        };
        oop.inherits(TemplateTextHighlightRules, TextHighlightRules);

        var Mode = function () {
            TextMode.call(this);
            this.HighlightRules = TemplateTextHighlightRules;
            embedding.delegateToJanitor(this);
        };
        oop.inherits(Mode, TextMode);

        (function () {
            // outside the code, a comment is a comment of the template, which leaves no trace in the output
            this.blockComment = {start: "<%--", end: "--%>"};
            this.$id = "ace/mode/janitor_template";
        }).call(Mode.prototype);

        exports.TemplateTextHighlightRules = TemplateTextHighlightRules;
        exports.Mode = Mode;
    });

ace.define("ace/mode/janitor_template_html",
    ["require", "exports", "module", "ace/lib/oop", "ace/mode/html", "ace/mode/html_highlight_rules",
        "ace/mode/janitor_template_embedding"],
    function (require, exports, module) {
        "use strict";

        var oop = require("ace/lib/oop");
        var HtmlMode = require("ace/mode/html").Mode;
        var HtmlHighlightRules = require("ace/mode/html_highlight_rules").HtmlHighlightRules;
        var embedding = require("ace/mode/janitor_template_embedding");

        var TemplateHtmlHighlightRules = function () {
            HtmlHighlightRules.call(this);
            embedding.embedJanitor(this);
            this.normalizeRules();
        };
        oop.inherits(TemplateHtmlHighlightRules, HtmlHighlightRules);

        // no syntax check of the HTML: the worker of the HTML mode knows nothing of the template syntax, and ACE only
        // starts it for the HTML mode itself
        var Mode = function () {
            HtmlMode.call(this);
            this.HighlightRules = TemplateHtmlHighlightRules;
            // the HTML mode has delegates for its scripts and styles, which have to stay
            var htmlModes = this.$modes;
            var htmlEmbeds = this.$embeds;
            embedding.delegateToJanitor(this);
            for (var prefix in htmlModes) {
                if (!this.$modes[prefix]) {
                    this.$modes[prefix] = htmlModes[prefix];
                }
            }
            this.$embeds = this.$embeds.concat(htmlEmbeds || []);
        };
        oop.inherits(Mode, HtmlMode);

        (function () {
            this.$id = "ace/mode/janitor_template_html";
        }).call(Mode.prototype);

        exports.TemplateHtmlHighlightRules = TemplateHtmlHighlightRules;
        exports.Mode = Mode;
    });
