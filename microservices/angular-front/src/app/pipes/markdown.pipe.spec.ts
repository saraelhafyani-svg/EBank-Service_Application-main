import { MarkdownPipe } from './markdown.pipe';

describe('MarkdownPipe', () => {
  const render = (text: string) => new MarkdownPipe().transform(text);

  it('formats bold, italic and code', () => {
    expect(render('**a** *b* `c`')).toBe('<p><strong>a</strong> <em>b</em> <code>c</code></p>');
  });

  it('builds lists', () => {
    expect(render('- one\n- two\n1. three')).toBe('<ul><li>one</li><li>two</li></ul><ol><li>three</li></ol>');
  });

  it('builds tables', () => {
    const html = render('| Name | Id |\n|---|---|\n| Imane | 2 |');
    expect(html).toContain('<th>Name</th><th>Id</th>');
    expect(html).toContain('<tr><td>Imane</td><td>2</td></tr>');
  });

  it('keeps code blocks as they are', () => {
    expect(render('```\n**x**\n```')).toBe('<pre><code>**x**</code></pre>');
  });

  it('never outputs HTML coming from the answer', () => {
    expect(render('<img src=x onerror=alert(1)>')).toBe('<p>&lt;img src=x onerror=alert(1)&gt;</p>');
  });
});
