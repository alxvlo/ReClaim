<%-- Needs ${pg} (a Page) and ${base} (path + filters, ending in ? or &). The including page declares the c taglib. --%>
<c:if test="${pg.pages > 1}">
    <nav aria-label="Pages">
        <ul class="pagination">
            <c:forEach var="n" items="${pg.pageNumbers}">
                <li class="page-item ${n == pg.page ? 'active' : ''}">
                    <a class="page-link" href="<c:out value='${base}page=${n}&sort=${param.sort}&dir=${param.dir}'/>">${n}</a>
                </li>
            </c:forEach>
        </ul>
    </nav>
</c:if>
<p class="text-muted small">${pg.total} result${pg.total == 1 ? '' : 's'}</p>
