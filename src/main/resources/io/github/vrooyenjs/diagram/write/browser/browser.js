// Shows the types of classes.js. The part of the address after # is the full name of the type.
// For a member, a colon and the member follow it.
(() => {
  const byId = new Map(project.types.map((type) => [type.id, type]));
  const links = new Map();
  const element = (id) => document.getElementById(id);
  const dark = matchMedia("(prefers-color-scheme: dark)");
  let draws = 0;
  let scale = 1;
  let shown = null;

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

  // The name of a member, for example find(String). No other member of its type has the same.
  const keyOf = (member) =>
    member.name + (member.parameters ? "(" + member.parameters.map(textOf).join(", ") + ")" : "");

  const textOf = (type) =>
    type.map((part) => (Array.isArray(part) ? part[0] : part)).join("");

  const addressOf = (id, member) =>
    "#" + encodeURIComponent(id) + (member ? ":" + encodeURIComponent(keyOf(member)) : "");

  const linkTo = (id, text, member) => {
    const link = document.createElement("a");
    link.href = addressOf(id, member);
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
        summary.textContent = type.label;
        summary.title = type.package;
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

  // The list leaves out the start that all packages share, so this line says it.
  const showPrefix = () => {
    const { package: name, label } = project.types[0];
    const prefix = name.slice(0, name.length - label.length);
    element("prefix").textContent = prefix && "Each package starts with " + prefix;
  };

  const selected = () => {
    try {
      const [id, key] = location.hash.slice(1).split(":").map(decodeURIComponent);
      const type = byId.get(id) ?? project.types[0];
      const member = [...type.fields, ...type.methods].find((other) => keyOf(other) === key);
      return { type, member };
    } catch {
      return { type: project.types[0] };
    }
  };

  // What each line says of the type at its start and at its end, and how it looks.
  const lines = {
    inheritance: ["extends", "is extended by", "solid line, open triangle"],
    realization: ["implements", "is implemented by", "dotted line, open triangle"],
    composition: ["makes and holds", "is made and held by", "filled diamond"],
    aggregation: ["holds many of", "is one of many in", "open diamond"],
    association: ["holds", "is held by", "solid arrow"],
    dependency: ["uses", "is used by", "dotted arrow"],
  };

  // The diagram shows a type of another package only as a parent or the type of a field.
  const isDrawn = (from, relation, to) =>
    from.package === to.package || relation.kind !== "dependency";

  // Describes the lines of the type itself, and not those between the types near it.
  const fillRelations = (type) => {
    const sentences = new Map();
    const add = (words, look, other) => {
      if (!sentences.has(words)) {
        sentences.set(words, { look, others: [] });
      }
      sentences.get(words).others.push(other);
    };
    for (const relation of type.relations) {
      const other = byId.get(relation.target);
      if (isDrawn(type, relation, other)) {
        const [words, , look] = lines[relation.kind];
        add(relation.count === "0..1" ? "can hold" : words, look, other);
      }
    }
    for (const kind of Object.keys(lines)) {
      for (const other of project.types) {
        const isNear = other.package === type.package && other !== type;
        if (isNear && other.relations.some((r) => r.kind === kind && r.target === type.id)) {
          add(lines[kind][1], lines[kind][2], other);
        }
      }
    }
    const area = element("relations");
    area.querySelector("p").textContent =
      type.name + (sentences.size ? ":" : " has no line to another type.");
    area.querySelector("ul").replaceChildren(
      ...[...sentences].map(([words, { look, others }]) => {
        const item = document.createElement("li");
        const names = others.flatMap((other, index) => [
          index === 0 ? " " : index === others.length - 1 ? " and " : ", ",
          other === type ? "itself" : linkTo(other.id, other.name),
        ]);
        const note = document.createElement("span");
        note.textContent = " (" + look + ")";
        item.append(words, ...names, note);
        return item;
      }),
    );
  };

  // Gives the picture its own size times the scale. The area around it has the scroll bars.
  const setScale = (value) => {
    const area = element("diagram");
    const svg = area.querySelector("svg");
    if (!svg) {
      return;
    }
    const next = Math.min(Math.max(value, 0.05), 4);
    const view = area.getBoundingClientRect();
    const middle = [view.left + area.clientWidth / 2, view.top + area.clientHeight / 2];
    const before = svg.getBoundingClientRect();
    const point = [(middle[0] - before.left) / scale, (middle[1] - before.top) / scale];
    const { width, height } = svg.viewBox.baseVal;
    svg.style.maxWidth = "none";
    svg.style.width = width * next + "px";
    svg.style.height = height * next + "px";
    // What is in the middle stays there.
    const after = svg.getBoundingClientRect();
    area.scrollLeft += after.left + point[0] * next - middle[0];
    area.scrollTop += after.top + point[1] * next - middle[1];
    scale = next;
  };

  const fit = () => {
    const area = element("diagram");
    const svg = area.querySelector("svg");
    if (svg) {
      const { width, height } = svg.viewBox.baseVal;
      setScale(Math.min(area.clientWidth / width, area.clientHeight / height, 1));
    }
  };

  // Puts the box of a type in the middle. If it is too large for that, its top left corner shows.
  const goToType = (type) => {
    const area = element("diagram");
    const link = [...area.querySelectorAll("a")].find(
      (other) => decodeURIComponent(other.href.baseVal.slice(1)) === type.id,
    );
    if (link) {
      const box = link.getBoundingClientRect();
      const view = area.getBoundingClientRect();
      area.scrollLeft += box.left - view.left - Math.max((view.width - box.width) / 2, 16);
      area.scrollTop += box.top - view.top - Math.max((view.height - box.height) / 2, 16);
    }
  };

  const isPrivate = (member) => member.access.startsWith("private");

  const isVisible = (member) => element("private").control.checked || !isPrivate(member);

  // Only the methods of the type itself have eight spaces before them, in the order of the list.
  const diagramOf = (type) => {
    let index = 0;
    return type.diagram
      .split("\n")
      .filter((line) => !line.startsWith(" ".repeat(8)) || isVisible(type.methods[index++]))
      .join("\n");
  };

  // The picture has a line for each visible method of its type, in the same order.
  const addMethodLinks = (type) => {
    const methods = type.methods.filter(isVisible);
    const box = [...element("diagram").querySelectorAll("a")].find(
      (link) => link.getAttribute("xlink:href") === addressOf(type.id),
    );
    box?.querySelectorAll(".methods-group > .label").forEach((line, index) => {
      const method = methods[index];
      line.classList.add("own");
      line.dataset.member = keyOf(method);
      line.addEventListener("click", (event) => {
        // Without this, the link of the box also counts.
        event.preventDefault();
        location.hash = addressOf(type.id, method);
      });
    });
  };

  // A drag moves the picture. It must not also count as a click on a type.
  const addDrag = () => {
    const area = element("diagram");
    let start = null;
    let moved = false;
    area.addEventListener("pointerdown", (event) => {
      moved = false;
      // A finger already scrolls the area.
      if (event.button === 0 && event.pointerType === "mouse") {
        start = [event.clientX + area.scrollLeft, event.clientY + area.scrollTop];
      }
    });
    addEventListener("pointermove", (event) => {
      if (!start) {
        return;
      }
      const left = start[0] - event.clientX;
      const top = start[1] - event.clientY;
      if (moved || Math.hypot(left - area.scrollLeft, top - area.scrollTop) > 4) {
        moved = true;
        area.classList.add("dragged");
        area.scrollLeft = left;
        area.scrollTop = top;
      }
    });
    addEventListener("pointerup", () => {
      start = null;
      area.classList.remove("dragged");
    });
    area.addEventListener("dragstart", (event) => event.preventDefault());
    area.addEventListener(
      "click",
      (event) => {
        if (moved) {
          event.preventDefault();
          event.stopPropagation();
          moved = false;
        }
      },
      true,
    );
  };

  const draw = async (type) => {
    draws++;
    const own = draws;
    const target = element("diagram");
    try {
      const { svg } = await mermaid.render("diagram" + own, diagramOf(type));
      // A slow diagram must not replace that of a newer selection.
      if (own === draws) {
        target.innerHTML = svg;
        addMethodLinks(type);
        showMember(selected());
        setScale(1);
        goToType(type);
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
  const rowsOf = (type, member) => {
    const row = document.createElement("tr");
    row.dataset.member = keyOf(member);
    const name = row.insertCell();
    name.append(linkTo(type.id, member.name, member));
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
    about.dataset.member = keyOf(member);
    const cell = about.insertCell();
    cell.colSpan = 3;
    cell.append(docOf(member));
    return [row, about];
  };

  const fillTable = (type, id, members) => {
    element(id).hidden = members.length === 0;
    element(id)
      .querySelector("tbody")
      .replaceChildren(...members.flatMap((member) => rowsOf(type, member)));
  };

  const fillMembers = (type) => {
    const values = type.fields.filter((field) => field.constant);
    element("values").hidden = values.length === 0;
    element("values")
      .querySelector("ul")
      .replaceChildren(
        ...values.map((value) => {
          const item = document.createElement("li");
          item.dataset.member = keyOf(value);
          item.append(linkTo(type.id, value.name, value), docOf(value));
          return item;
        }),
      );
    fillTable(
      type,
      "fields",
      type.fields.filter((field) => !field.constant && isVisible(field)),
    );
    fillTable(type, "methods", type.methods.filter(isVisible));
  };

  // Shows the comment of the member, or that of the type if there is no member.
  const showMember = ({ type, member }) => {
    const [name, access, back] = element("member").children;
    element("about").classList.toggle("of-member", member !== undefined);
    element("member").hidden = member === undefined;
    if (member) {
      const result = textOf(member.type);
      name.textContent = keyOf(member) + (result && ": " + result);
      access.textContent = member.access;
      back.href = addressOf(type.id);
      element("doc").innerHTML = member.doc || "<p>This member has no comment.</p>";
    } else {
      element("doc").innerHTML = type.doc;
    }
    const key = member && keyOf(member);
    document.querySelectorAll("[data-member]").forEach((part) => {
      part.classList.toggle("chosen", part.dataset.member === key);
    });
  };

  // A new member of the same type keeps the diagram and the place in the lists.
  const show = () => {
    const { type, member } = selected();
    document.title = (member ? type.name + "." + member.name : type.name) + " - " + project.title;
    if (type !== shown) {
      showType(type);
    }
    // Without the panel, the selection of a member shows nothing.
    if (member && element("docs").hidden) {
      showPanel("docs", true);
    }
    showMember({ type, member });
  };

  const showType = (type) => {
    shown = type;
    element("package").textContent = type.package;
    element("name").textContent = type.name;
    element("kind").textContent = type.kind || "Class";
    fillMembers(type);
    fillRelations(type);
    element("docs").scrollTop = 0;
    links.forEach((link) => link.removeAttribute("aria-current"));
    const link = links.get(type.id);
    link.setAttribute("aria-current", "page");
    link.closest("details").open = true;
    link.scrollIntoView({ block: "nearest" });
    draw(type);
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

  // A web browser can refuse to keep a value for a page on a disk. The page then works without it.
  const kept = (key) => {
    try {
      return localStorage.getItem("mermaid-classes." + key);
    } catch {
      return null;
    }
  };

  const keep = (key, value) => {
    try {
      localStorage.setItem("mermaid-classes." + key, value);
    } catch {
      // The choice still counts for this visit.
    }
  };

  // The sizes in pixels that the user chose. Without a choice, the size depends on the window.
  const sizes = { list: Number(kept("list")), docs: Number(kept("docs")) };
  const smallest = 160;
  const smallestMiddle = 240;

  // Gives the panels their sizes. The diagram between them always keeps some space.
  const setPanels = () => {
    const area = element("diagram");
    const before = area.offsetWidth;
    const isOpen = (id) => !element(id).hidden;
    const wanted = {
      list: sizes.list || Math.min(innerWidth * 0.2, 320),
      docs: sizes.docs || Math.min(innerWidth * 0.32, 512),
    };
    let space = innerWidth - smallestMiddle - (isOpen("docs") ? smallest : 0);
    for (const id of ["list", "docs"]) {
      const most = Math.max(space, smallest);
      const size = isOpen(id) ? Math.round(Math.min(Math.max(wanted[id], smallest), most)) : 0;
      document.body.style.setProperty("--" + id, size + "px");
      const divider = element(id + "-divider");
      divider.hidden = !isOpen(id);
      divider.ariaValueMin = smallest;
      divider.ariaValueMax = Math.round(most);
      divider.ariaValueNow = size;
      const button = element(id + "-button");
      button.ariaExpanded = isOpen(id);
      button.title = (isOpen(id) ? "Hide the " : "Show the ") + (id === "list" ? "list" : "details");
      button.ariaLabel = button.title;
      space = innerWidth - smallestMiddle - size;
    }
    // What is in the middle of the diagram stays there.
    area.scrollLeft += (before - area.offsetWidth) / 2;
  };

  const showPanel = (id, isOpen) => {
    element(id).hidden = !isOpen;
    keep(id + "Open", isOpen);
    setPanels();
  };

  const addPanel = (id) => {
    const divider = element(id + "-divider");
    // The list grows to the right, and the details grow to the left.
    const direction = id === "list" ? 1 : -1;
    const resize = (size) => {
      sizes[id] = Math.min(Math.max(size, smallest), Number(divider.ariaValueMax));
      setPanels();
      keep(id, sizes[id]);
    };
    let start = null;
    divider.addEventListener("pointerdown", (event) => {
      if (event.button === 0) {
        divider.setPointerCapture(event.pointerId);
        start = element(id).offsetWidth - direction * event.clientX;
      }
    });
    divider.addEventListener("pointermove", (event) => {
      if (start !== null) {
        resize(start + direction * event.clientX);
      }
    });
    divider.addEventListener("lostpointercapture", () => {
      start = null;
    });
    divider.addEventListener("keydown", (event) => {
      const step = { ArrowLeft: -20, ArrowRight: 20 }[event.key];
      if (step) {
        event.preventDefault();
        resize(element(id).offsetWidth + direction * step);
      }
    });
    element(id + "-button").addEventListener("click", () => showPanel(id, element(id).hidden));
    element(id).hidden = kept(id + "Open") === "false";
  };

  const addPrivateSwitch = () => {
    const box = element("private").control;
    box.checked = kept("showPrivate") !== "false";
    box.addEventListener("change", () => {
      keep("showPrivate", box.checked);
      fillMembers(shown);
      showMember(selected());
      if (shown.methods.some(isPrivate)) {
        draw(shown);
      }
    });
  };

  setTheme();
  addPrivateSwitch();
  addPanel("list");
  addPanel("docs");
  setPanels();
  addEventListener("resize", setPanels);
  addDrag();
  element("smaller").addEventListener("click", () => setScale(scale / 1.25));
  element("larger").addEventListener("click", () => setScale(scale * 1.25));
  element("fit").addEventListener("click", fit);
  element("full").addEventListener("click", () => {
    setScale(1);
    goToType(selected().type);
  });
  // Without Ctrl, the wheel scrolls.
  element("diagram").addEventListener(
    "wheel",
    (event) => {
      if (event.ctrlKey) {
        event.preventDefault();
        setScale(scale * (event.deltaY < 0 ? 1.1 : 1 / 1.1));
      }
    },
    { passive: false },
  );
  element("project").textContent = project.title;
  showPrefix();
  fillTree();
  show();
  addEventListener("hashchange", () => {
    const before = shown;
    show();
    if (shown !== before) {
      element("name").focus();
    }
  });
  dark.addEventListener("change", () => {
    setTheme();
    draw(selected().type);
  });
  element("search").addEventListener("input", search);
  element("search").addEventListener("keydown", (event) => {
    if (event.key === "Enter") {
      element("packages").querySelector("details:not([hidden]) li:not([hidden]) a")?.click();
    }
  });
})();
