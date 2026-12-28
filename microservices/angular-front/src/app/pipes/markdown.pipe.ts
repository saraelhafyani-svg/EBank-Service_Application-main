import { Pipe, PipeTransform } from '@angular/core';

const escape = (text: string) =>
  text.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');

const inline = (text: string) =>
  text.replace(/`([^`]+)`/g, '<code>$1</code>')
    .replace(/\*\*([^*]+)\*\*/g, '<strong>$1</strong>')
    .replace(/\*([^*\s][^*]*)\*/g, '<em>$1</em>');

const cells = (row: string) => row.trim().replace(/^\||\|$/g, '').split('|').map(c => inline(c.trim()));
const isRow = (line: string | undefined) => !!line && line.trim().startsWith('|');

/**
 * The Markdown an AI answer usually contains: headings, lists, tables, bold, italic and code.
 * The text is escaped first, and Angular sanitizes the result again in [innerHTML].
 */
@Pipe({ name: 'markdown' })
export class MarkdownPipe implements PipeTransform {
  transform(source: string): string {
    const html: string[] = [];
    const lines = escape(source).split(/\r?\n/);
    let list = '';
    const closeList = () => { if (list) { html.push(`</${list}>`); list = ''; } };

    for (let i = 0; i < lines.length; i++) {
      const line = lines[i];
      const item = /^\s*(?:([-*])|\d+\.)\s+(.*)$/.exec(line);
      const heading = /^#{1,6}\s+(.*)$/.exec(line);
      if (item) {
        const type = item[1] ? 'ul' : 'ol';
        if (list !== type) { closeList(); html.push(`<${type}>`); list = type; }
        html.push(`<li>${inline(item[2])}</li>`);
        continue;
      }
      closeList();
      if (line.trim().startsWith('```')) {
        const code: string[] = [];
        while (++i < lines.length && !lines[i].trim().startsWith('```')) code.push(lines[i]);
        html.push(`<pre><code>${code.join('\n')}</code></pre>`);
      } else if (isRow(line) && /^[\s|:-]+$/.test(lines[i + 1] ?? '') && isRow(lines[i + 1])) {
        const head = cells(line).map(c => `<th>${c}</th>`).join('');
        const rows: string[] = [];
        i++;
        while (isRow(lines[i + 1])) rows.push(`<tr>${cells(lines[++i]).map(c => `<td>${c}</td>`).join('')}</tr>`);
        html.push(`<table class="table table-sm"><thead><tr>${head}</tr></thead><tbody>${rows.join('')}</tbody></table>`);
      } else if (heading) {
        html.push(`<h6>${inline(heading[1])}</h6>`);
      } else if (line.trim()) {
        html.push(`<p>${inline(line)}</p>`);
      }
    }
    closeList();
    return html.join('');
  }
}
