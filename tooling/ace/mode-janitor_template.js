// noinspection JSUnusedGlobalSymbols

/*
 * ACE editor modes for Janitor templates (see com.eischet.janitor.template.TemplateParser): text of some host language with
 * Janitor code in <% statements %>, <%= expressions %> and ${expressions}, and comments in <%-- --%>.
 *
 * The embedding is a function that works on the highlighting rules of any host language. This file builds three modes with it:
 *
 *   ace/mode/janitor_template        plain text as the host
 *   ace/mode/janitor_template_html   HTML as the host
 *   ace/mode/janitor_template_sql    SQL as the host
 *
 * All need mode-janitor.js, the HTML mode needs ACE's mode-html.js as well, the SQL mode ACE's mode-sql.js. ACE does not load the files a mode depends on,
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

ace.define("ace/mode/janitor_template_sql",
    ["require", "exports", "module", "ace/lib/oop", "ace/mode/sql", "ace/mode/sql_highlight_rules",
        "ace/mode/text_highlight_rules", "ace/mode/janitor_template_embedding"],
    function (require, exports, module) {
        "use strict";

        var oop = require("ace/lib/oop");
        var SqlMode = require("ace/mode/sql").Mode;
        var SqlHighlightRules = require("ace/mode/sql_highlight_rules").SqlHighlightRules;
        var TextHighlightRules = require("ace/mode/text_highlight_rules").TextHighlightRules;
        var embedding = require("ace/mode/janitor_template_embedding");

        /*
         * The rules of ACE's SQL mode, with strings and comments as states of their own instead of single tokens: the parser
         * finds code inside of them, too, e.g. in where name = '<%= name %>', so the code has to be able to start there.
         */
        var TemplateSqlHighlightRules = function () {
            var hostRules = new SqlHighlightRules().getRules().start;
            var start = [];
            var quoted = function (quote, state) {
                start.push({token: "string", regex: quote, push: state});
                return [
                    {token: "string", regex: quote, next: "pop"},
                    {defaultToken: "string"}
                ];
            };
            var states = {"start": start};
            start.push({token: "comment", regex: "--", push: "sql-line-comment"});
            start.push({token: "comment", regex: "/\\*", push: "sql-block-comment"});
            states["sql-string-double"] = quoted('"', "sql-string-double");
            states["sql-string-single"] = quoted("'", "sql-string-single");
            states["sql-string-backtick"] = quoted("`", "sql-string-backtick");
            states["sql-line-comment"] = [
                // also at the start of the next line: the end of a line is not seen when code ends there
                {token: "comment", regex: "$|^", next: "pop"},
                {defaultToken: "comment"}
            ];
            states["sql-block-comment"] = [
                {token: "comment", regex: "\\*/", next: "pop"},
                {defaultToken: "comment"}
            ];
            // everything else as the SQL mode has it: numbers, keywords, operators, parentheses
            hostRules.forEach(function (rule) {
                var token = typeof rule.token === "string" ? rule.token : "";
                if (token.indexOf("comment") !== 0 && token.indexOf("string") !== 0) {
                    start.push({token: rule.token, regex: rule.regex, caseInsensitive: rule.caseInsensitive});
                }
            });
            this.$rules = states;
            embedding.embedJanitor(this);
            this.normalizeRules();
        };
        oop.inherits(TemplateSqlHighlightRules, TextHighlightRules);

        var Mode = function () {
            SqlMode.call(this);
            this.HighlightRules = TemplateSqlHighlightRules;
            embedding.delegateToJanitor(this);
        };
        oop.inherits(Mode, SqlMode);

        (function () {
            this.$id = "ace/mode/janitor_template_sql";
        }).call(Mode.prototype);

        exports.TemplateSqlHighlightRules = TemplateSqlHighlightRules;
        exports.Mode = Mode;
    });
