# Packaging Ranisim 2.7.1

All packaging sources are kept in `packaging/` and consume the compiled JAR built by:

```sh
python3 -B scripts/create-jar.py
```

All three build scripts support `--stage-only` to prepare deterministic staging directories when packaging tools are provisioned in a separate environment, and honor `SOURCE_DATE_EPOCH` for reproducible timestamps. Generated packages are written to `dist/` (gitignored).

---

## Debian / Ubuntu (`.deb`)

**Prerequisites:** `dpkg-deb` (from `dpkg`), `fakeroot` (optional if `dpkg-deb --root-owner-group` is supported), `tar`, `xz-utils`.

**Build:**

```sh
packaging/debian/build-deb.sh --jar ranisim-2.7.1.jar --out dist
```

- Automatically selects `all` when `native/gestures.so` is absent or host architecture (e.g. `amd64`) when bundled. Override with `--arch all` or `--arch amd64`.
- Declares Java runtime dependency: `default-jre | java8-runtime | java11-runtime | java17-runtime | java21-runtime`.
- Installs `/usr/bin/ranisim`, `/usr/share/ranisim/ranisim-2.7.1.jar`, `.desktop` entry, `.circ` MIME association, hicolor icons (`16`, `24`, `48`, `64`, `128`), and docs.
- **Verify & Clean Uninstall:**
  ```sh
  dpkg-deb -I dist/ranisim_2.7.1-1_*.deb
  dpkg-deb -c dist/ranisim_2.7.1-1_*.deb
  sudo apt install ./dist/ranisim_2.7.1-1_*.deb
  sudo apt remove --purge ranisim
  ```

---

## Fedora / RHEL / openSUSE (`.rpm`)

**Prerequisites:** `rpmbuild` (from `rpm-build`), `tar`, `gzip`.

**Build:**

```sh
packaging/rpm/build-rpm.sh --jar ranisim-2.7.1.jar --out dist
```

- Uses `packaging/rpm/ranisim.spec` (`Version: 2.7.1`, `License: GPL-2.0-or-later`, `Requires: java >= 1.8.0`).
- Automatically builds `noarch` when `native/gestures.so` is absent, or host arch when bundled (override with `--arch noarch`).
- **Verify & Clean Uninstall:**
  ```sh
  rpm -qpil dist/ranisim-2.7.1-1*.rpm
  sudo dnf install ./dist/ranisim-2.7.1-1*.rpm
  sudo dnf remove ranisim
  ```

---

## Windows NSIS Installer (`.exe`)

**Prerequisites:** `makensis` (NSIS 3.x, works on Windows or Linux/macOS cross-builds).

**Build:**

```sh
packaging/windows/build-nsis.sh --jar ranisim-2.7.1.jar --out dist
```

- Builds `dist/Ranisim-2.7.1-Setup.exe` from `packaging/windows/ranisim.nsi`.
- Uses `www/root/logisim.ico`, windowless `ranisim-launcher.vbs` (plus `ranisim.cmd`), checks for Java 8+ (`JAVA_HOME`, Registry, `PATH`), installs Start Menu and optional Desktop shortcuts, optionally associates `.circ` files, and registers an Add/Remove Programs uninstaller (`Uninstall.exe`) that cleanly removes all files, shortcuts, and registry entries (restoring `.circ` cleanly if owned by Ranisim).
- **Silent install / uninstall on Windows:**
  ```cmd
  Ranisim-2.7.1-Setup.exe /S
  "%ProgramFiles%\Ranisim\Uninstall.exe" /S
  ```
