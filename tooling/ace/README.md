# ACE Editor mode for Janitor

The file mode-janitor.js implements a Janitor mode for the [ACE editor](https://ace.c9.io/):

* syntax highlighting for all tokens of the grammar (`janitor-lang/src/main/antlr4/com/eischet/janitor/lang/Janitor.g4`),
  including regex, date and duration literals, escape sequences and the "#!" line
* folding of blocks, lists, maps and multi-line comments
* auto-indent after an opening bracket, outdent on the closing one, auto-pairing of brackets and quotes
* line and block comment toggling (Ctrl+/, Ctrl+Shift+/)
* the keywords for ACE's basic autocompletion (ext-language_tools)

Copy mode-janitor.js next to ace.js (or into ACE's modePath) and select the mode with `session.setMode("ace/mode/janitor")`;
ACE loads the file on demand.

Tested with ACE 1.4.7 and 1.45.2. demo.html shows the mode with all kinds of tokens; serve this folder with any web server
(e.g. `jwebserver -d .`) and open demo.html, demo.html?ace=1.4.7 or demo.html?theme=monokai.

When the grammar changes, update the highlighting rules and the sample code in demo.html.

## Templates

The file mode-janitor_template.js implements modes for Janitor templates (`com.eischet.janitor.template.TemplateParser`): text of
a host language with Janitor code in `<% statements %>`, `<%= expressions %>` and `${expressions}`, and comments in `<%-- --%>`.

* `ace/mode/janitor_template`: plain text as the host
* `ace/mode/janitor_template_html`: HTML as the host; the code is found anywhere, e.g. in attribute values, styles and scripts
* `ace/mode/janitor_template_sql`: SQL as the host; the code is found in strings and comments, too

Inside the code, highlighting, comment toggling and indentation are those of the Janitor mode. The embedding is a function
(`embedJanitor` in `ace/mode/janitor_template_embedding`) that works on the highlighting rules of any host language, so a mode for
another host takes a few lines.

All modes need mode-janitor.js, the HTML mode needs ACE's mode-html.js as well, the SQL mode ACE's mode-sql.js. ACE does not load the files a mode depends on:
load them, then mode-janitor_template.js, before selecting a mode; the head of the file shows how. demo-template.html shows the
modes (demo-template.html?host=text for plain text, ?host=sql for SQL).


# Further Reading

https://ace.c9.io/#nav=higlighter

https://github.com/ajaxorg/ace/blob/master/src/mode/javascript_highlight_rules.js

https://github.com/ajaxorg/ace/blob/master/tool/tmtheme.js
