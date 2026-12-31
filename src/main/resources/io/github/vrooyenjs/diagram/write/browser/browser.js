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
      maxTextSize: 10000000,
      maxEdges: 100000,
    });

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
      const link = document.createElement("a");
      link.href = "#" + encodeURIComponent(type.id);
      link.textContent = type.name;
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

  const show = () => {
    const type = selected();
    document.title = type.name + " - " + project.title;
    element("package").textContent = type.package;
    element("name").textContent = type.name;
    element("kind").textContent = type.kind || "Class";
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
