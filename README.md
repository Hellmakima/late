# Late

Late is a minimal Tasks and todos manager.

## Install

```bash
git clone https://github.com/hellmakima/late.git
cd late
uv run late
# edit pyproject.toml to use proper libraries 
# (remove [tool.uv] section and replace all deps with fastapi[standard])
```

_For runnign on Termux, edit the pyproject.toml file to use this_
This is due to pydantic compatibility issues.

```toml
dependencies = [
    "pydantic>=2.12,<2.13"
]

[tool.uv]
extra-index-url = ["https://termux-user-repository.github.io/pypi/"]
inedx-strategy = "unsafe-first-match"
```

## Tech
fastapi
jinja
htmx
tailwindcss
daisyui