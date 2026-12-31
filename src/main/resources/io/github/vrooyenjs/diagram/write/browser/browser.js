// Shows the types of classes.js. The part of the address after # is the full name of the type.
(() => {
  const byId = new Map(project.types.map((type) => [type.id, type]));
  const links = new Map();
  const element = (id) => document.getElementById(id);
  const dark = matchMedia("(prefers-color-scheme: dark)");
  let draws = 0;

  // "strict" keeps scripts out of a diagram. The links still work.
  const setTheme = () =>
    mermaid.initialize({
      startOnLoad: false,
      securityLevel: "strict",
      theme: dark.matches ? "dark" : "default",
      class: { hideEmptyMembersBox: true },
      maxTextSize: 10000000,
      maxEdges: 100000,
    });

  const linkTo = (id, text) => {
    const link = document.createElement("a");
    link.href = "#" + encodeURIComponent(id);
    link.textContent = text;
    return link;
  };

  const fillTree = () => {
    const lists = new Map();
    for (const type of project.types) {
      if (!lists.has(type.package)) {
        const group = document.createElement("details");
        const summary = document.createElement("summary");
        const list = document.createElement("ul");
        summary.textContent = type.package;
        group.append(summary, list);
        element("packages").append(group);
        lists.set(type.package, list);
      }
      const item = document.createElement("li");
      const link = linkTo(type.id, type.name);
      item.append(link);
      lists.get(type.package).append(item);
      links.set(type.id, link);
    }
  };

  const selected = () => {
    try {
      return byId.get(decodeURIComponent(location.hash.slice(1))) ?? project.types[0];
    } catch {
      return project.types[0];
    }
  };

  const draw = async (type) => {
    draws++;
    const own = draws;
    const target = element("diagram");
    try {
      const { svg } = await mermaid.render("diagram" + own, type.diagram);
      // A slow diagram must not replace that of a newer selection.
      if (own === draws) {
        target.innerHTML = svg;
      }
    } catch (error) {
      if (own === draws) {
        target.textContent = "Mermaid cannot draw this diagram: " + error.message;
      }
    }
  };

  // A part of a type is a text, or a pair of a text and the full name of a type to go to.
  const partsOf = (type) =>
    type.map((part) => (Array.isArray(part) ? linkTo(part[1], part[0]) : part));

  // The plugin makes this HTML, and leaves out each element that it does not know.
  const docOf = (member) => {
    const doc = document.createElement("div");
    doc.className = "doc";
    doc.innerHTML = member.doc;
    return doc;
  };

  // A field or a method has one row, and one more for its comment.
  const rowsOf = (member) => {
    const row = document.createElement("tr");
    const name = row.insertCell();
    name.append(member.name);
    if (member.parameters) {
      const parameters = member.parameters.flatMap((type) => [", ", ...partsOf(type)]);
      name.append("(", ...parameters.slice(1), ")");
    }
    row.insertCell().append(...partsOf(member.type));
    const access = row.insertCell();
    access.className = "access";
    access.textContent = member.access;
    if (!member.doc) {
      return [row];
    }
    const about = document.createElement("tr");
    about.className = "about";
    const cell = about.insertCell();
    cell.colSpan = 3;
    cell.append(docOf(member));
    return [row, about];
  };

  const fillTable = (id, members) => {
    element(id).hidden = members.length === 0;
    element(id)
      .querySelector("tbody")
      .replaceChildren(...members.flatMap(rowsOf));
  };

  const fillMembers = (type) => {
    const values = type.fields.filter((field) => field.constant);
    element("values").hidden = values.length === 0;
    element("values")
      .querySelector("ul")
      .replaceChildren(
        ...values.map((value) => {
          const item = document.createElement("li");
          item.append(value.name, docOf(value));
          return item;
        }),
      );
    fillTable(
      "fields",
      type.fields.filter((field) => !field.constant),
    );
    fillTable("methods", type.methods);
  };

  const show = () => {
    const type = selected();
    document.title = type.name + " - " + project.title;
    element("package").textContent = type.package;
    element("name").textContent = type.name;
    element("kind").textContent = type.kind || "Class";
    element("doc").innerHTML = type.doc;
    fillMembers(type);
    links.forEach((link) => link.removeAttribute("aria-current"));
    const link = links.get(type.id);
    link.setAttribute("aria-current", "page");
    link.closest("details").open = true;
    link.scrollIntoView({ block: "nearest" });
    return draw(type);
  };

  // While there is a search, each package with a match is open.
  const search = () => {
    const words = element("search").value.trim().toLowerCase();
    let found = 0;
    for (const group of element("packages").children) {
      let matches = 0;
      for (const item of group.querySelectorAll("li")) {
        const id = decodeURIComponent(item.firstChild.hash.slice(1));
        item.hidden = !id.toLowerCase().includes(words);
        matches += item.hidden ? 0 : 1;
      }
      group.hidden = matches === 0;
      group.open = words !== "" || group.querySelector("[aria-current]") !== null;
      found += matches;
    }
    element("nothing").hidden = found > 0;
  };

  setTheme();
  element("project").textContent = project.title;
  fillTree();
  show();
  addEventListener("hashchange", () => {
    show();
    element("name").focus();
  });
  dark.addEventListener("change", () => {
    setTheme();
    draw(selected());
  });
  element("search").addEventListener("input", search);
  element("search").addEventListener("keydown", (event) => {
    if (event.key === "Enter") {
      element("packages").querySelector("details:not([hidden]) li:not([hidden]) a")?.click();
    }
  });
})();
